package com.studyontv.tv

import android.content.Context
import android.view.KeyEvent
import android.widget.FrameLayout

/** Window root: inspect native keys before a WebView provider can consume them. */
internal class GateInputFrame(context: Context, private val dispatchNative: (KeyEvent) -> Boolean) : FrameLayout(context) {
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        if (dispatchNative(event)) true else super.dispatchKeyEvent(event)
}
