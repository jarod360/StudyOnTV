package com.studyontv.tv

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebView

class GateOverlay(
    private val context: Context,
    private val windowType: Int,
    private val goHome: (() -> Boolean)? = null
) {
    private val handler = Handler(Looper.getMainLooper())
    private val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var web: WebView? = null
    private var frame: GateInputFrame? = null
    private val confirmPress = TvConfirmPress()
    private var attached = false
    private var currentReason = ""
    private val qaRoute: String get() = if (windowType == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
        "overlay-accessibility" else "overlay-application"
    private var upCount = 0
    private var lastUp = 0L
    private var downCount = 0
    private var lastDown = 0L
    private val gesture = ParentGestureKeys(context,
        onShortOk = {
            web?.let { WebShell(context).dispatchKey(it, KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)) }
        },
        onGranted = { GateService.hideGates(); hide() })
    val isShowing: Boolean get() = attached

    fun show(reason: String): Boolean {
        if (attached) return true
        val page = if (reason == "timeup") "quiz" else "lock?reason=$reason"
        val view = web ?: WebShell(context).create("about:blank").also { created ->
            created.addJavascriptInterface(Bridge(), "SOTVNative")
            created.viewTreeObserver.addOnWindowFocusChangeListener { hasFocus ->
                QaInputProbe.lifecycle(qaRoute, "focus", hasFocus)
                if (!hasFocus) gesture.reset()
                if (!hasFocus) confirmPress.reset()
            }
            // Keep the non-TV legacy path; TV keys are captured by the real window root.
            if (!DeviceBridge.isTv(context)) created.setOnKeyListener { _, _, event -> dispatchGateKey(event) }
            web = created
            currentReason = reason
            created.loadUrl(Prefs.localBase(context) + "#/$page")
        }
        if (reason != currentReason) {
            currentReason = reason
            view.loadUrl(Prefs.localBase(context) + "#/$page")
        }
        val root = frame ?: GateInputFrame(context) { event ->
            DeviceBridge.isTv(context) && dispatchGateKey(event)
        }.also {
            it.addView(view, android.widget.FrameLayout.LayoutParams(-1, -1))
            frame = it
        }
        val params = WindowManager.LayoutParams(-1, -1, windowType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE)
        params.gravity = Gravity.TOP or Gravity.START
        params.title = "StudyOnTV gate"
        return try {
            view.visibility = View.VISIBLE
            manager.addView(root, params)
            attached = true
            QaInputProbe.lifecycle(qaRoute, "shown", view.hasWindowFocus())
            view.requestFocus()
            true
        } catch (e: Exception) {
            hide()
            false
        }
    }

    fun suspend() {
        gesture.reset()
        confirmPress.reset()
        val root = frame ?: return
        QaInputProbe.lifecycle(qaRoute, "suspend", root.hasWindowFocus())
        if (attached) try { manager.removeViewImmediate(root) } catch (_: Exception) { }
        attached = false
    }

    fun hide() {
        gesture.reset()
        val view = web ?: return
        suspend()
        web = null
        frame?.removeAllViews()
        frame = null
        view.destroy()
    }

    private fun dispatchGateKey(event: KeyEvent): Boolean {
        val created = web ?: return false
        QaInputProbe.confirm(qaRoute, event, created.hasWindowFocus())
        val key = event.keyCode
        if (gesture.handle(event)) {
            upCount = 0; downCount = 0
            return true
        }
        if (DeviceBridge.isTv(context) && confirmPress.consume(event)) return true
        if (event.action != KeyEvent.ACTION_DOWN) return key == KeyEvent.KEYCODE_BACK
        if (key == KeyEvent.KEYCODE_DPAD_UP && event.repeatCount == 0) {
            val now = android.os.SystemClock.elapsedRealtime()
            upCount = if (now - lastUp < 1600) upCount + 1 else 1
            lastUp = now
            if (upCount >= 5) { upCount = 0; Bridge().openParent(); return true }
        } else if (event.repeatCount == 0) upCount = 0
        if (key == KeyEvent.KEYCODE_DPAD_DOWN && event.repeatCount == 0) {
            val now = android.os.SystemClock.elapsedRealtime()
            downCount = if (now - lastDown < 1600) downCount + 1 else 1
            lastDown = now
            if (downCount >= 5) {
                downCount = 0
                Bridge().openParentMode()
                return true
            }
        } else if (event.repeatCount == 0) downCount = 0
        if (key == KeyEvent.KEYCODE_BACK) return true
        return WebShell(context).dispatchKey(created, key, event)
    }

    private inner class Bridge {
        @JavascriptInterface fun qaConfirmEvent(kind: String, repeat: Boolean) {
            QaInputProbe.dom(qaRoute + "-web", kind, repeat)
        }
        @JavascriptInterface fun apiToken(): String = AdminAuth.deviceToken
        @JavascriptInterface fun deviceInfo(): String = org.json.JSONObject()
            .put("platform", if (DeviceBridge.isTv(context)) "android-tv" else "android").toString()
        @JavascriptInterface fun answerInput(voice: Boolean) {
            handler.post {
                web?.let { InputSupport.open(context, it, voice) }
                if (InputSupport.active) suspend()
            }
        }
        @JavascriptInterface fun openParent() {
            handler.post {
                GateService.hideGates()
                hide()
                context.startActivity(Intent(context, ParentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        @JavascriptInterface fun openParentMode() {
            handler.post {
                GateService.hideGates()
                hide()
                context.startActivity(Intent(context, ParentModeActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        @JavascriptInterface fun exitToLauncher() {
            val status = DeviceRuntime.learning.status()
            if (!ParentMode.active(DeviceRuntime.store) &&
                (status.getString("reason").isNotEmpty() || status.optLong("remainingSeconds") <= 0)) return
            handler.post {
                hide()
                if (goHome?.invoke() != true) context.startActivity(Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    companion object {
        @Suppress("DEPRECATION")
        fun applicationWindowType(): Int = if (Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE

        fun canDraw(context: Context): Boolean = try {
            if (Build.VERSION.SDK_INT >= 23) Settings.canDrawOverlays(context)
            else context.checkCallingOrSelfPermission(android.Manifest.permission.SYSTEM_ALERT_WINDOW) == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) { false }
    }
}
