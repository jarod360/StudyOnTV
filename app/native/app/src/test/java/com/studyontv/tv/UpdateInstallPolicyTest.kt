package com.studyontv.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateInstallPolicyTest {
    private fun state(
        ready: Boolean = false, allowed: Boolean = true, busy: Boolean = false,
        hasUrl: Boolean = true, feedback: UpdateFeedback = UpdateFeedback.NONE
    ) = updateInstallState(hasUrl, busy, ready, allowed, feedback)

    @Test fun noUrlIsDisabledEvenForAnOldCachedApk() {
        assertEquals(UpdateInstallState.UNAVAILABLE, state(ready = true, hasUrl = false))
        assertFalse(UpdateInstallState.UNAVAILABLE.enabled)
    }

    @Test fun downloadInProgressCannotStartAnotherOperation() {
        assertEquals(UpdateInstallState.DOWNLOADING, state(ready = true, busy = true))
        assertFalse(UpdateInstallState.DOWNLOADING.enabled)
    }

    @Test fun missingPermissionBeforeDownloadDoesNotOpenSystemSettings() {
        assertEquals(UpdateInstallState.DOWNLOAD, state(allowed = false))
    }

    @Test fun downloadingBeforeGrantKeepsApkAndShowsPermissionThenInstall() {
        assertEquals(UpdateInstallState.PERMISSION, state(ready = true, allowed = false))
        assertEquals(UpdateInstallState.INSTALL, state(ready = true, allowed = true))
        assertTrue(UpdateInstallState.INSTALL.enabled)
    }

    @Test fun missingSettingsHasManualGuidanceAndGrantClearsIt() {
        val failed = UpdateFeedback.SETTINGS_UNAVAILABLE
        assertEquals(UpdateInstallState.PERMISSION_SETTINGS_UNAVAILABLE,
            state(ready = true, allowed = false, feedback = failed))
        assertEquals(UpdateInstallState.INSTALL, state(ready = true, allowed = true, feedback = failed))
    }

    @Test fun rejectedInstallerRetriesWithoutRedownloading() {
        assertEquals(UpdateInstallState.INSTALL_FAILED, state(ready = true, feedback = UpdateFeedback.INSTALL_FAILED))
        assertEquals(UpdateInstallState.DOWNLOAD, state(ready = false, feedback = UpdateFeedback.INSTALL_FAILED))
    }

    @Test fun canceledOrHiddenInstallDialogCanRetry() {
        assertEquals(UpdateInstallState.INSTALL_REQUESTED, state(ready = true, feedback = UpdateFeedback.INSTALL_REQUESTED))
        assertTrue(UpdateInstallState.INSTALL_REQUESTED.enabled)
    }

    @Test fun downloadFailureIsDistinctFromInstallFailure() {
        assertEquals(UpdateInstallState.DOWNLOAD_FAILED, state(feedback = UpdateFeedback.DOWNLOAD_FAILED))
        assertEquals(UpdateInstallState.INSTALL, state(ready = true, feedback = UpdateFeedback.DOWNLOAD_FAILED))
    }
}
