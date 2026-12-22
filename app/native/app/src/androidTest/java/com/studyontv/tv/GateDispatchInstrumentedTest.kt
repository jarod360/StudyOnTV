package com.studyontv.tv

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Real Android emulator framework tests. No real TV, credentials or gesture sequence is used. */
@RunWith(AndroidJUnit4::class)
class GateDispatchInstrumentedTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private fun waitFor(latch: CountDownLatch) { assertTrue("UI callback timed out", latch.await(15, TimeUnit.SECONDS)) }
    private fun event(action: Int, key: Int = KeyEvent.KEYCODE_DPAD_CENTER, repeat: Int = 0): KeyEvent {
        val t = SystemClock.uptimeMillis()
        return KeyEvent(t, t, action, key, repeat)
    }
    private fun fixture(web: WebView, done: CountDownLatch) {
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) { done.countDown() }
        }
        web.loadDataWithBaseURL(null, "<html><body><script>window.n=0;window.m=0;window.TV={select:function(){window.n++},move:function(){window.m++}};</script></body></html>", "text/html", "UTF-8", null)
    }
    private fun count(web: WebView, expression: String): Int {
        val done = CountDownLatch(1); var result = -1
        instrumentation.runOnMainSync { web.evaluateJavascript(expression) { result = it.toInt(); done.countDown() } }
        waitFor(done); return result
    }
    @After fun stopService() { context.stopService(Intent(context, GateService::class.java)) }

    @Test fun realActivityWindowDispatchReachesOuterFrameBeforeWebViewProvider() {
        // The two production overlay types share this exact window-root class.
        for (type in listOf(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)) {
            ActivityScenario.launch(ParentActivity::class.java).use { scenario ->
                val actions = mutableListOf<Int>(); var providerCalls = 0
                scenario.onActivity { activity ->
                    val child = object : WebView(activity) {
                        override fun dispatchKeyEvent(event: KeyEvent): Boolean { providerCalls++; return super.dispatchKeyEvent(event) }
                    }
                    val frame = GateInputFrame(activity) { key -> actions.add(key.action); true }
                    frame.addView(child, ViewGroup.LayoutParams(-1, -1))
                    activity.setContentView(frame); child.requestFocus()
                }
                instrumentation.waitForIdleSync()
                instrumentation.sendKeySync(event(KeyEvent.ACTION_DOWN))
                instrumentation.sendKeySync(event(KeyEvent.ACTION_UP))
                instrumentation.waitForIdleSync()
                assertEquals("outer capture missing for type $type", listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP), actions)
                assertEquals("WebView provider saw a consumed native key", 0, providerCalls)
            }
        }
    }

    @Test fun bothOverlayRootsPreserveSuspendReshowDestroyAndOrdinaryKeyBehavior() {
        // Host adapter attaches the actual GateOverlay root into a real Activity window;
        // it does not emulate Android's overlay permission/token system.
        for (type in listOf(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)) {
            ActivityScenario.launch(ParentActivity::class.java).use { scenario ->
                lateinit var gate: GateOverlay; lateinit var root: ViewGroup; lateinit var web: WebView
                var adds = 0; var removes = 0; val loaded = CountDownLatch(1)
                scenario.onActivity { activity ->
                    val wm = object : WindowManager by activity.windowManager {
                        override fun addView(view: View, params: ViewGroup.LayoutParams) {
                            assertEquals(type, (params as WindowManager.LayoutParams).type)
                            adds++; root = view as ViewGroup; activity.setContentView(root)
                        }
                        override fun removeViewImmediate(view: View) {
                            removes++; (view.parent as? ViewGroup)?.removeView(view)
                        }
                    }
                    val ctx = object : ContextWrapper(activity) {
                        override fun getSystemService(name: String): Any? = if (name == Context.WINDOW_SERVICE) wm else super.getSystemService(name)
                    }
                    gate = GateOverlay(ctx, type)
                    assertTrue(gate.show("timeup")); assertTrue(gate.isShowing)
                    assertTrue(root is GateInputFrame)
                    web = root.getChildAt(0) as WebView; fixture(web, loaded)
                }
                waitFor(loaded)
                scenario.onActivity {
                    assertTrue(gate.show("timeup")); assertEquals(1, adds)
                    root.dispatchKeyEvent(event(KeyEvent.ACTION_DOWN))
                    for (r in 0..40) root.dispatchKeyEvent(event(KeyEvent.ACTION_DOWN, repeat = r))
                    root.dispatchKeyEvent(event(KeyEvent.ACTION_UP))
                    root.dispatchKeyEvent(event(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT))
                    root.dispatchKeyEvent(event(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, 1))
                }
                assertEquals("held confirmation selected more than one answer", 1, count(web, "window.n"))
                assertEquals("direction repeat no longer navigates", 2, count(web, "window.m"))
                scenario.onActivity {
                    root.dispatchKeyEvent(event(KeyEvent.ACTION_DOWN)); root.dispatchKeyEvent(event(KeyEvent.ACTION_UP))
                }
                assertEquals("independent second confirmation was lost", 2, count(web, "window.n"))
                val original = web
                scenario.onActivity {
                    InputSupport.open(it, web, false); assertFalse(InputSupport.active)
                    gate.suspend(); assertFalse(gate.isShowing); assertEquals(1, removes)
                    assertTrue(gate.show("timeup")); assertEquals(2, adds)
                    assertSame(original, root.getChildAt(0)); root.dispatchWindowFocusChanged(false); root.dispatchWindowFocusChanged(true)
                    root.dispatchKeyEvent(event(KeyEvent.ACTION_DOWN)); root.dispatchKeyEvent(event(KeyEvent.ACTION_UP))
                }
                assertEquals("focus restoration or reshow lost ordinary input", 3, count(web, "window.n"))
                scenario.onActivity {
                    val oldRoot = root
                    gate.hide(); assertFalse(gate.isShowing); assertEquals(2, removes); assertEquals(0, oldRoot.childCount)
                    assertTrue(gate.show("timeup")); assertEquals(3, adds)
                    assertNotSame(original, root.getChildAt(0)); gate.hide(); assertEquals(3, removes)
                }
            }
        }
    }

    @Test fun mainActivityOrdinaryConfirmationUsesSamePhysicalPressRule() {
        // Fresh emulator setup only; real password setup routine, no alternate credential enrolled.
        AdminAuth.setPassword(context, "emulator-fixture-only")
        Prefs.setOnboarded(context, true)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var web: WebView; val loaded = CountDownLatch(1)
            scenario.onActivity { activity ->
                val content = activity.findViewById<ViewGroup>(android.R.id.content)
                web = content.getChildAt(0) as WebView; fixture(web, loaded)
            }
            waitFor(loaded)
            scenario.onActivity { activity ->
                activity.dispatchKeyEvent(event(KeyEvent.ACTION_DOWN))
                for (r in 0..40) activity.dispatchKeyEvent(event(KeyEvent.ACTION_DOWN, repeat = r))
                activity.dispatchKeyEvent(event(KeyEvent.ACTION_UP))
                activity.dispatchKeyEvent(event(KeyEvent.ACTION_DOWN)); activity.dispatchKeyEvent(event(KeyEvent.ACTION_UP))
                activity.dispatchKeyEvent(event(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT))
                activity.dispatchKeyEvent(event(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, 1))
            }
            assertEquals(2, count(web, "window.n")); assertEquals(2, count(web, "window.m"))
        }
        Prefs.setOnboarded(context, false)
    }
}
