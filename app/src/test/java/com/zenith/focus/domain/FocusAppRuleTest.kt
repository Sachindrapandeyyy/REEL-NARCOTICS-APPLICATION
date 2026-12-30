package com.zenith.focus.domain

import com.zenith.focus.data.repository.AppLockRepositoryImpl
import com.zenith.focus.domain.model.*
import com.zenith.focus.feature.applock.toggleVisibleSelection
import org.junit.Assert.*
import org.junit.Test

class FocusAppRuleTest {
    private val pkg = "com.whatsapp"
    private fun config(mode: AppLockMode, enabled: Boolean = true) = AppLockConfig(
        enabled, mapOf(pkg to LockedAppRule(pkg, "WhatsApp", mode))
    )

    @Test fun cannotRestartAnActiveCountdownOrStartInThePast() {
        val lock = LockState(isActive = true, startTimeMillis = 100L, endTimeMillis = 5000L)
        assertFalse(lock.canStartUntil(2000L, 1000L))
        assertFalse(lock.canStartUntil(8000L, 1000L))
        assertTrue(lock.canStartUntil(8000L, 5000L))
        assertFalse(LockState().canStartUntil(1000L, 1000L))
    }

    @Test fun elapsedNuclearTimerDoesNotRestartAfterWallClockRollback() {
        val session = com.zenith.focus.domain.nuclear.NuclearSession(
            startTimeMillis = 10000L, endTimeMillis = 15000L,
            startElapsedRealtime = 1000L, durationMillis = 5000L,
            status = com.zenith.focus.domain.nuclear.NuclearSessionStatus.ACTIVE
        )
        assertEquals(0L, session.remainingMillis(9000L, 6000L))
        assertFalse(session.isCurrentlyActive(9000L, 6001L))
        assertEquals(2000L, session.remainingMillis(13000L, 500L))
    }

    @Test fun focusRuleFollowsSessions() {
        val rules = config(AppLockMode.FOCUS)
        assertFalse(rules.isPackageLocked(pkg, false))
        assertTrue(rules.isPackageLocked(pkg.uppercase(), false, true))
        assertTrue(rules.isPackageLocked(pkg, true, false))
        assertFalse(config(AppLockMode.NUCLEAR_ONLY).isPackageLocked(pkg, false, true))
        assertFalse(config(AppLockMode.FOCUS, false).isPackageLocked(pkg, false, true))
        assertTrue(config(AppLockMode.FOCUS, false).isPackageLocked(pkg, true, false))
        assertTrue(config(AppLockMode.BOTH).isPackageLocked(pkg, false, false))
    }

    @Test fun focusAndLegacyRulesRoundTrip() {
        AppLockMode.values().forEach { mode ->
            val rules = config(mode).lockedApps
            val json = AppLockRepositoryImpl.serializeRules(rules)
            assertEquals(rules, AppLockRepositoryImpl.deserializeRules(json))
        }
    }

    @Test fun pickerKeepsEssentialFunctionsAvailable() {
        for (p in listOf("com.android.settings", "com.android.systemui", "com.google.android.dialer",
            "com.android.emergency", "com.zenith.focus", "com.zenith.focus.preview", "vendor.home")) {
            assertFalse(AppLockEligibility.canLock(p, setOf("vendor.home")))
        }
        for (p in listOf(pkg, "com.google.android.gm", "org.telegram.messenger", "com.camera", "com.udemy.android")) {
            assertTrue(AppLockEligibility.canLock(p))
        }
    }

    @Test fun filterSelectAllDoesNotReplaceHiddenSelections() {
        val prior = setOf("old")
        val visible = setOf("new")
        assertEquals(setOf("old", "new"), toggleVisibleSelection(prior, visible))
        assertEquals(prior, toggleVisibleSelection(prior + visible, visible))
        assertEquals(prior, toggleVisibleSelection(prior, emptySet()))
    }
}
