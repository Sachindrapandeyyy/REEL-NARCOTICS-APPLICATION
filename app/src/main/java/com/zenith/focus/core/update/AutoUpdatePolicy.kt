package com.zenith.focus.core.update

internal object AutoUpdatePolicy {
    private const val CHECK_INTERVAL = 6 * 60 * 60 * 1000L
    private const val RETRY_DELAY = 5 * 60 * 1000L

    fun canCheck(state: UpdateState) = state is UpdateState.Idle || state is UpdateState.UpToDate

    fun isDue(now: Long, lastSuccess: Long, lastAttempt: Long): Boolean {
        fun elapsed(since: Long, interval: Long) = since <= 0 || now < since || now - since >= interval
        return elapsed(lastSuccess, CHECK_INTERVAL) && elapsed(lastAttempt, RETRY_DELAY)
    }
}
