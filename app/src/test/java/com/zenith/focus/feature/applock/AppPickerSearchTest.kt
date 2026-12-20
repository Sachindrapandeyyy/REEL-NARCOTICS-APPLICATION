package com.zenith.focus.feature.applock

import com.zenith.focus.domain.model.InstalledAppInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPickerSearchTest {
    private val gpay = InstalledAppInfo("com.google.android.apps.nbu.paisa.user", "GPay")

    @Test fun googlePayIsHiddenOnlyWhenBrowsingUnselectedApps() {
        assertFalse(gpay.matchesPickerQuery("", false))
        assertFalse(gpay.copy(appName = "Google Pay").matchesPickerQuery("  ", false))
        assertTrue(gpay.copy(isLocked = true).matchesPickerQuery("", false))
        assertTrue(gpay.matchesPickerQuery("", true))
    }

    @Test fun explicitSearchCanStillFindGooglePay() {
        assertTrue(gpay.matchesPickerQuery(" google PAY ", false))
        assertTrue(gpay.copy(appName = "Google Pay").matchesPickerQuery("gpay", false))
        assertTrue(gpay.matchesPickerQuery("paisa.user", false))
        assertFalse(gpay.matchesPickerQuery("maps", true))
    }

    @Test fun unrelatedAppsAndPackageSearchRemainAvailable() {
        val app = InstalledAppInfo("org.example.reader", "Payday Reader")
        assertTrue(app.matchesPickerQuery("", false))
        assertTrue(app.matchesPickerQuery("day", false))
        assertTrue(app.matchesPickerQuery("EXAMPLE", false))
        assertFalse(app.matchesPickerQuery("GPay", false))
    }
}
