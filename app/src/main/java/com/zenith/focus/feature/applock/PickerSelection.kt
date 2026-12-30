package com.zenith.focus.feature.applock

internal fun toggleVisibleSelection(selected: Set<String>, visible: Set<String>): Set<String> =
    if (selected.containsAll(visible)) selected - visible else selected + visible
