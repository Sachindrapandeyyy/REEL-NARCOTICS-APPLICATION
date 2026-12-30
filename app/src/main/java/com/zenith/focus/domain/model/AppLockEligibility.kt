package com.zenith.focus.domain.model

/** User-selected whole-app rules are independent of automatic content scanning exemptions. */
object AppLockEligibility {
    private val protectedPackages = setOf(
        "android", "com.zenith.focus", "com.zenith.focus.preview", "com.android.settings",
        "com.google.android.settings", "com.android.phone", "com.android.server.telecom",
        "com.android.contacts", "com.android.mms", "com.google.android.apps.messaging",
        "com.samsung.android.messaging", "com.sh.smart.caller"
    )
    private val protectedComponents = listOf(
        "systemui", "incallui", "dialer", "emergency", "permissioncontroller",
        "packageinstaller", "inputmethod", "keyboard", "keyguard", "cellbroadcast",
        "deskclock", "alarmclock", "clockpackage", "bbkclock"
    )

    fun canLock(packageName: String, reserved: Set<String> = emptySet()): Boolean {
        val pkg = packageName.trim().lowercase()
        return pkg.isNotEmpty() && pkg !in protectedPackages && pkg !in reserved &&
            protectedComponents.none(pkg::contains)
    }
}
