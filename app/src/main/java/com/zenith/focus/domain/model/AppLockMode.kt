package com.zenith.focus.domain.model

enum class AppLockMode(val displayName: String, val description: String) {
    FOCUS("Focus", "During Focus Lock and Nuclear sessions"),
    NUCLEAR_ONLY("Nuclear", "Only during Nuclear sessions"),
    PERMANENT("24/7", "All day while App Lock is on"),
    BOTH("24/7", "All day while App Lock is on") // Legacy saved value
}
