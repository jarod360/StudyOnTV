package com.studyontv.tv

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject





class UpdateActivity : Activity() {
    private var requiredUpdate = false
    private var allowPermissionSettings = false
    private var updateButton: TextView? = null
    private lateinit var updateStatus: TextView
    private var release = OfferedTvUpdate("", "")
    private var downloading = false
    private var foreground = false
    private var feedback = UpdateFeedback.NONE

    override fun onResume() {
        super.onResume()
        foreground = true
        if (!downloading) renderUpdateButton()
    }

    override fun onPause() {
        foreground = false
        super.onPause()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        // A verified parent's manual check must not inherit the stale auto-prompt.
        if (intent == null || downloading) return
        setIntent(intent)
        recreate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        immersive()

        val data = try {
            JSONObject(intent.getStringExtra("payload") ?: "{}")
        } catch (e: Exception) {
            JSONObject()
        }
        requiredUpdate = data.optBoolean("force", false)
        allowPermissionSettings = intent.getBooleanExtra(EXTRA_FROM_PARENT_SETTINGS, false)
        val latest = data.optString("latest", "")
        val current = data.optString("current", Updater.currentVersion(this))
        val notes = data.optString("notes", "")
            .lineSequence()
            .filter { !it.contains("[force]", true) && it.isNotBlank() }
            .joinToString("\n")
        release = OfferedTvUpdate(latest, data.optString("url", ""))

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(0xFF0A0A0C.toInt())
        root.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        root.setPadding(dp(120), dp(36), dp(120), dp(24))

        root.addView(label(getString(R.string.app_name) + " · TV 版", 16f, 0xFFFFB020.toInt(), 4))
        root.addView(label("发现新版本 v$latest", 30f, Color.WHITE, 8))
        root.addView(label(if (requiredUpdate)
            "当前 v$current · 必须更新后才能继续使用"
            else "当前 v$current · 可稍后更新", 16f, 0xFFA9B7CE.toInt(), 14))

        if (notes.isNotEmpty()) {
            root.addView(label("更新内容", 13f, 0xFF8E8E96.toInt(), 6, Gravity.START))

            val note = TextView(this)
            note.text = notes
            note.setTextColor(0xFFD6DEEC.toInt())
            note.textSize = 15f
            note.setLineSpacing(dp(8).toFloat(), 1.05f)
            note.setPadding(dp(28), dp(20), dp(28), dp(20))
            note.background = solid(0xFF141416.toInt(), 16)

            val scroll = ScrollView(this)
            scroll.addView(note)
            val slp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(170))
            root.addView(scroll, slp)
        }

        val spacer = View(this)
        root.addView(spacer, LinearLayout.LayoutParams(1, dp(22)))

        val go = TextView(this)
        go.textSize = 20f
        go.gravity = Gravity.CENTER
        go.setTextColor(0xFF14100A.toInt())
        go.background = gradient(0xFFFFC24A.toInt(), 0xFFFF6A1F.toInt(), 30)
        go.isFocusable = true
        go.setOnFocusChangeListener { view, focused ->
            view.scaleX = if (focused) 1.05f else 1f
            view.scaleY = if (focused) 1.05f else 1f
        }
        go.setOnClickListener { startUpdate(go) }
        updateButton = go
        root.addView(go, LinearLayout.LayoutParams(dp(320), dp(58)))

        updateStatus = label("", 12f, 0xFF6E8BC4.toInt(), 10)
        root.addView(updateStatus)

        setContentView(root)
        renderUpdateButton()
        if (go.isEnabled) go.requestFocus()
        // Auto-download may install as before when permission already exists,
        // but it must never open a system permission page without a button press.
        if (intent.getBooleanExtra("auto", false) && release.available) {
            go.post { startUpdate(go, fromClick = false) }
        }
    }

    
    private fun label(text: String, size: Float, color: Int, bottomMarginDp: Int,
                      gravity: Int = Gravity.CENTER_HORIZONTAL): TextView {
        val v = TextView(this)
        v.text = text
        v.setTextColor(color)
        v.textSize = size
        v.gravity = gravity
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.bottomMargin = dp(bottomMarginDp)
        v.layoutParams = lp
        return v
    }

    
    private fun currentState() = updateInstallState(
        hasUrl = release.available,
        downloading = downloading,
        apkReady = !downloading && ApkInstaller.alreadyDownloaded(this, release),
        canInstall = ApkInstaller.canRequestInstall(this),
        settingsAllowed = allowPermissionSettings,
        feedback = feedback
    )

    private fun renderUpdateButton() {
        val button = updateButton ?: return
        val state = currentState()
        button.isEnabled = state.enabled
        button.text = state.button
        updateStatus.text = state.description
    }

    private fun handOffInstall() {
        feedback = if (ApkInstaller.install(this, release)) {
            UpdateFeedback.INSTALL_REQUESTED
        } else UpdateFeedback.INSTALL_FAILED
        renderUpdateButton()
    }

    private fun startUpdate(button: TextView, fromClick: Boolean = true) {
        if (!foreground || isFinishing || isDestroyed) return
        when (currentState()) {
            UpdateInstallState.UNAVAILABLE, UpdateInstallState.DOWNLOADING -> return
            UpdateInstallState.PERMISSION_PARENT_REQUIRED -> {
                // Even a forced update can reach the existing password gate,
                // without exposing system settings to an unauthenticated prompt.
                if (fromClick) startActivity(Intent(this, ParentActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                        or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS))
                return
            }
            UpdateInstallState.PERMISSION, UpdateInstallState.PERMISSION_SETTINGS_UNAVAILABLE -> {
                if (fromClick) {
                    feedback = if (ApkInstaller.openInstallPermission(this)) {
                        UpdateFeedback.NONE
                    } else UpdateFeedback.SETTINGS_UNAVAILABLE
                }
                renderUpdateButton()
                return
            }
            UpdateInstallState.INSTALL, UpdateInstallState.INSTALL_FAILED, UpdateInstallState.INSTALL_REQUESTED -> {
                handOffInstall()
                return
            }
            UpdateInstallState.DOWNLOAD, UpdateInstallState.DOWNLOAD_FAILED -> Unit
        }

        feedback = UpdateFeedback.NONE
        downloading = true
        renderUpdateButton()
        Thread {
            val downloaded = ApkInstaller.download(this, release) { percent ->
                runOnUiThread {
                    if (!isFinishing && !isDestroyed && downloading)
                        button.text = if (percent in 1..99) "下载中 $percent%" else "正在准备…"
                }
            }
            runOnUiThread {
                downloading = false
                if (!isFinishing && !isDestroyed) {
                    if (!downloaded) {
                        feedback = UpdateFeedback.DOWNLOAD_FAILED
                        renderUpdateButton()
                    } else if (!foreground || !ApkInstaller.canRequestInstall(this)) {
                        // Keep the validated APK; don't start an installer while this page is hidden.
                        renderUpdateButton()
                    } else {
                        handOffInstall()
                    }
                }
            }
        }.apply { isDaemon = true }.start()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (!requiredUpdate) finish() }

    @Suppress("DEPRECATION")
    private fun immersive() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            )
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun solid(color: Int, radiusDp: Int): android.graphics.drawable.Drawable =
        android.graphics.drawable.GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
        }

    companion object {
        internal const val EXTRA_FROM_PARENT_SETTINGS = "fromParentSettings"
    }

    private fun gradient(from: Int, to: Int, radiusDp: Int): android.graphics.drawable.Drawable =
        android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(from, to)
        ).apply { cornerRadius = dp(radiusDp).toFloat() }
}
