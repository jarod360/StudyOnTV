package com.studyontv.tv

import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent

/** Temporary QA metadata only. Never log direction keys, text, credentials or sequences. */
internal object QaInputProbe {
    private const val TAG = "SOTV_QA_INPUT"
    fun confirm(route: String, event: KeyEvent, focus: Boolean) {
        if (!BuildConfig.QA_PARENT_MODE_TEST || event.keyCode !in listOf(
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)) return
        val phase = when (event.action) {
            KeyEvent.ACTION_DOWN -> "confirm-down"
            KeyEvent.ACTION_UP -> "confirm-up"
            else -> return
        }
        Log.i(TAG, "route=$route phase=$phase t=${SystemClock.elapsedRealtime()} eventT=${event.eventTime} downT=${event.downTime} repeat=${event.repeatCount} canceled=${event.isCanceled} focus=$focus")
    }
    fun lifecycle(route: String, phase: String, focus: Boolean? = null) {
        if (!BuildConfig.QA_PARENT_MODE_TEST) return
        Log.i(TAG, "route=$route phase=$phase t=${SystemClock.elapsedRealtime()} focus=$focus")
    }
    fun dom(route: String, kind: String, repeat: Boolean) {
        if (!BuildConfig.QA_PARENT_MODE_TEST || kind !in listOf("down", "up", "selection")) return
        Log.i(TAG, "route=$route phase=dom-$kind t=${SystemClock.elapsedRealtime()} repeat=$repeat")
    }
}
