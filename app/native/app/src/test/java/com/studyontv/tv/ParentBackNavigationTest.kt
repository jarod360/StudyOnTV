package com.studyontv.tv

import org.junit.Assert.*
import org.junit.Test

class ParentBackNavigationTest {
    @Test fun verifiedSettingsReturnsToMenu() {
        assertEquals(ParentScreen.OPTIONS, parentBackTarget(ParentScreen.GESTURE_SETTINGS, true))
    }
    @Test fun verifiedEntryReturnsOneLevelOnly() {
        assertEquals(ParentScreen.GESTURE_SETTINGS, parentBackTarget(ParentScreen.GESTURE_ENTRY, true))
    }
    @Test fun passwordAndMenuRetainSystemExit() {
        assertNull(parentBackTarget(ParentScreen.PASSWORD, false))
        assertNull(parentBackTarget(ParentScreen.PASSWORD, true))
        assertNull(parentBackTarget(ParentScreen.OPTIONS, true))
    }
    @Test fun noUnverifiedScreenCanNavigateIntoAnAuthenticatedMenu() {
        for (screen in ParentScreen.values()) assertNull(parentBackTarget(screen, false))
    }
    @Test fun backStepsCannotLoopOrSkipLevels() {
        val settings = parentBackTarget(ParentScreen.GESTURE_ENTRY, true)!!
        val menu = parentBackTarget(settings, true)!!
        assertEquals(ParentScreen.OPTIONS, menu); assertNull(parentBackTarget(menu, true))
    }
}
