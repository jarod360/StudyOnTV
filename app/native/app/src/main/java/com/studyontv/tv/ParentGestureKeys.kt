package com.studyontv.tv

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent

/** Shared physical-key entry for overlay and legacy Activity routes. */
internal class ParentGestureKeys(
    private val context: Context,
    private val onShortOk: () -> Unit,
    private val onGranted: () -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private var state: ParentGestureState? = null
    private var busy = false
    private var generation = 0
    private val expire: Runnable = Runnable { state?.expire(); handler.removeCallbacks(arm) }
    private val arm: Runnable = Runnable {
        val s = state ?: return@Runnable
        if (!ParentGesture.canAttempt(context)) { s.reset(); return@Runnable }
        val result = s.longPress(SystemClock.elapsedRealtime())
        if (result.flags and ParentGestureState.CUE != 0) {
            // Normal sonification only: never unmute, change volume or request audio focus.
            try { (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager)
                .playSoundEffect(AudioManager.FX_KEY_CLICK) } catch (_: Exception) { }
            handler.postDelayed(expire, ParentGestureState.INPUT_MS)
        }
    }

    fun reset() {
        generation++
        state?.reset()
        state = null
        busy = false
        handler.removeCallbacks(arm)
        handler.removeCallbacks(expire)
    }

    fun handle(event: KeyEvent): Boolean {
        if (!DeviceBridge.isTv(context)) return false
        val n = ParentGesture.length(context)
        if (n == 0) { reset(); return false }
        if (event.isCanceled) { reset(); return true }
        val key = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> ParentGestureState.OK
            KeyEvent.KEYCODE_DPAD_UP -> ParentGestureState.U
            KeyEvent.KEYCODE_DPAD_DOWN -> ParentGestureState.D
            KeyEvent.KEYCODE_DPAD_LEFT -> ParentGestureState.L
            KeyEvent.KEYCODE_DPAD_RIGHT -> ParentGestureState.R
            else -> ParentGestureState.OTHER
        }
        if (busy) {
            if (event.action == KeyEvent.ACTION_UP) state?.release(key)
            return true
        }
        val s = state ?: ParentGestureState(n).also { state = it }
        val result = s.key(event.action, key, event.repeatCount, SystemClock.elapsedRealtime())
        if (s.waitingForHold() && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            handler.removeCallbacks(arm)
            handler.postDelayed(arm, ParentGestureState.HOLD_MS)
        } else if (!s.waitingForHold()) handler.removeCallbacks(arm)
        if (result.flags and ParentGestureState.CUE != 0) {
            if (!ParentGesture.canAttempt(context)) { s.reset(); return true }
            try { (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager)
                .playSoundEffect(AudioManager.FX_KEY_CLICK) } catch (_: Exception) { }
            handler.postDelayed(expire, ParentGestureState.INPUT_MS)
        }
        if (result.flags and ParentGestureState.SHORT_OK != 0) onShortOk()
        val candidate = result.attempt
        if (candidate != null) {
            handler.removeCallbacks(expire)
            busy = true
            val ticket = generation
            Thread {
                // No raw sequence is persisted or logged.
                val granted = ParentGesture.verify(context, candidate)
                handler.post {
                    if (ticket != generation) return@post
                    busy = false
                    if (granted && ParentGesture.configured(context)) {
                        ParentMode.enableFromGesture(DeviceRuntime.store)
                        onGranted()
                    }
                }
            }.start()
        }
        return result.consumed()
    }
}
