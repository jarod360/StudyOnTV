package com.studyontv.tv

/** Transient navigation state only; never persisted as an authenticated session. */
internal enum class ParentScreen { PASSWORD, OPTIONS, GESTURE_SETTINGS, GESTURE_ENTRY }

internal fun parentBackTarget(screen: ParentScreen, verified: Boolean): ParentScreen? {
    if (!verified) return null
    return when (screen) {
        ParentScreen.GESTURE_SETTINGS -> ParentScreen.OPTIONS
        ParentScreen.GESTURE_ENTRY -> ParentScreen.GESTURE_SETTINGS
        else -> null
    }
}
