package com.studyontv.tv

import org.junit.Assert.assertEquals
import org.junit.Test

class ForegroundDisplayPolicyTest {
    private fun info(
        service: Boolean = true, screen: Boolean? = true, locked: Boolean = false,
        gate: Boolean = false, allowed: Boolean = true, pkg: String? = "app.video",
        home: Boolean = false, label: String? = "AfuseKTV"
    ) = foregroundDisplay(service, screen, locked, gate, allowed, pkg, "com.studyontv.tv", home, label)

    @Test fun appUsesResolvedLabel() { assertEquals(ForegroundDisplay("app", "AfuseKTV"), info()) }
    @Test fun homeHasCanonicalName() { assertEquals(ForegroundDisplay("home", "系统桌面"), info(home = true)) }
    @Test fun screenOffNeverShowsLastApp() { assertEquals(ForegroundDisplay("screen_off"), info(screen = false)) }
    @Test fun unknownScreenDoesNotClaimUse() { assertEquals(ForegroundDisplay("unavailable"), info(screen = null)) }
    @Test fun lockedScreenNeverShowsLastApp() { assertEquals(ForegroundDisplay("locked"), info(locked = true)) }
    @Test fun stoppedServiceHasPriority() { assertEquals(ForegroundDisplay("service_off"), info(service = false, screen = false)) }
    @Test fun deniedAccessDoesNotExposeOldPackage() { assertEquals(ForegroundDisplay("unavailable"), info(allowed = false)) }
    @Test fun missingPackageDoesNotInventApp() { assertEquals(ForegroundDisplay("unavailable"), info(pkg = null)) }
    @Test fun invisiblePackageDoesNotPretendToKnowName() { assertEquals(ForegroundDisplay("unavailable"), info(label = null)) }
    @Test fun gateAndOwnAppShowStudyNotUnderlyingVideo() {
        assertEquals(ForegroundDisplay("study"), info(gate = true))
        assertEquals(ForegroundDisplay("own", "题了个题"), info(pkg = "com.studyontv.tv", allowed = false))
    }
    @Test fun labelsStripControlsAndStayBounded() {
        assertEquals(ForegroundDisplay("app", "Video"), info(label = "  Vi\nde\u0000o  "))
        assertEquals(80, info(label = "a".repeat(200)).name.length)
        assertEquals(ForegroundDisplay("unavailable"), info(label = "\n\u0000"))
    }
}
