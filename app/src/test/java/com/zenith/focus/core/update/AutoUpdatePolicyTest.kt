package com.zenith.focus.core.update

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class AutoUpdatePolicyTest {
    @Test fun checkOnFirstLaunchAndAfterSixHoursWithShorterRetries() {
        val now = 50_000_000L
        assertTrue(AutoUpdatePolicy.isDue(now, 0, 0))
        assertFalse(AutoUpdatePolicy.isDue(now, now - 1, 0))
        assertFalse(AutoUpdatePolicy.isDue(now, 0, now - 299_999))
        assertTrue(AutoUpdatePolicy.isDue(now, now - 21_600_000, now - 300_000))
        assertTrue(AutoUpdatePolicy.isDue(now, now + 1, now + 1))
    }

    @Test fun resumingFromInstallerOrPermissionScreenKeepsUserProgress() {
        val manifest = UpdateManifest(1, "com.zenith.focus", 42, "3.1.0", 1, false, "",
            ApkMetadata("https://example.org/app.apk", sizeBytes = 123, sha256 = "a".repeat(64)), emptyList())
        assertTrue(UpdateChecker(manifest.packageName, 41, "3.0.1").evaluate(manifest) is CheckResult.UpdateAvailable)
        assertTrue(UpdateChecker(manifest.packageName, 42, "3.1.0").evaluate(manifest) is CheckResult.UpToDate)
        for (state in listOf(UpdateState.Available(manifest, false), UpdateState.ReadyToInstall(File("a"),manifest),
            UpdateState.Installing, UpdateState.Checking, UpdateState.Downloading(1,1,100), UpdateState.Verifying,
            UpdateState.Failed(UpdateException.NetworkException("try again")))) {
            assertFalse(AutoUpdatePolicy.canCheck(state))
        }
        assertTrue(AutoUpdatePolicy.canCheck(UpdateState.Idle))
        assertTrue(AutoUpdatePolicy.canCheck(UpdateState.UpToDate(42,"3.1.0")))
    }
}
