package com.studyontv.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateInstallPolicyTest {
    private fun state(
        ready: Boolean = false, allowed: Boolean = true, busy: Boolean = false,
        hasUrl: Boolean = true, parentSettings: Boolean = true, feedback: UpdateFeedback = UpdateFeedback.NONE
    ) = updateInstallState(hasUrl, busy, ready, allowed, parentSettings, feedback)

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

    @Test fun automaticPromptCannotOpenInstallSettingsWhilePermissionIsMissing() {
        assertEquals(UpdateInstallState.PERMISSION_PARENT_REQUIRED,
            state(ready = true, allowed = false, parentSettings = false))
        assertFalse(UpdateInstallState.PERMISSION_PARENT_REQUIRED.enabled)
        assertEquals(UpdateInstallState.INSTALL, state(ready = true, allowed = true, parentSettings = false))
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
    @Test fun cacheMatchesTheSelectedReleaseAndAssetOnly() {
        val url = "https://example.com/family.21.apk"
        val release = OfferedTvUpdate("0.3.0-family.21", url)
        assertEquals(release.cacheName(), OfferedTvUpdate("v0.3.0-family.21", url).cacheName())
        assertNotEquals(release.cacheName(), release.copy(url = "https://other.example/family.21.apk").cacheName())
        assertNotEquals(release.cacheName(), release.copy(version = "0.3.0-family.22").cacheName())
        assertTrue(release.cacheName().matches(Regex("update-[0-9a-f]{64}\\.apk")))
    }

    @Test fun readyApkMustMatchPackageAndOfferedVersionAndBeNewerThanInstalled() {
        val release = OfferedTvUpdate("0.3.0-family.21", "https://example.com/family.21.apk")
        val tv = "com.studyontv.tv"
        assertTrue(release.matchesArchive(tv, 24, tv, 25, "0.3.0-family.21"))
        assertFalse(release.matchesArchive(tv, 24, tv, 26, "0.3.0-family.22"))
        assertFalse(release.matchesArchive(tv, 23, tv, 24, "0.3.0-family.20"))
        assertFalse(release.matchesArchive(tv, 25, tv, 25, "0.3.0-family.21"))
        assertFalse(release.matchesArchive(tv, 24, "com.studyontv.mobile", 25, "0.3.0-family.21"))
        assertFalse(release.matchesArchive(tv, 24, tv, 25, null))
        assertFalse(release.copy(url = "").matchesArchive(tv, 24, tv, 25, "0.3.0-family.21"))
    }
}
