package com.zenith.focus.feature.applock

import com.zenith.focus.domain.model.InstalledAppInfo

// Keep Google Pay out of the default list without making an existing lock or selection invisible.
internal fun InstalledAppInfo.matchesPickerQuery(query: String, selected: Boolean): Boolean {
    val term = query.trim()
    val isGooglePay = packageName == "com.google.android.apps.nbu.paisa.user" ||
        appName.equals("Google Pay", ignoreCase = true) || appName.equals("GPay", ignoreCase = true)
    if (term.isEmpty()) return !isGooglePay || isLocked || selected

    return appName.contains(term, ignoreCase = true) ||
        packageName.contains(term, ignoreCase = true) ||
        (isGooglePay && (term.equals("GPay", ignoreCase = true) || term.equals("Google Pay", ignoreCase = true)))
}
