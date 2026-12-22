package com.studyontv.tv

import org.junit.Assert.assertEquals
import org.junit.Test

class QaParentDurationTest {
    @Test fun alreadyVerifiedDurationMatchesExplicitBuildFlag() {
        assertEquals(if (BuildConfig.QA_PARENT_MODE_TEST) 120000L else 28800000L,
            ParentMode.verifiedGestureDurationMs())
    }
}
