package com.studyontv.tv

import android.view.KeyEvent

internal class TvConfirmPress {
    private val state = ConfirmPressState()
    fun consume(event: KeyEvent): Boolean =
        event.keyCode in listOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER) && state.consume(event.action, event.repeatCount)
    fun reset() = state.reset()
}
