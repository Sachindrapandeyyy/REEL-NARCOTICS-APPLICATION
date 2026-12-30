package com.zenith.focus.domain.nuclear

import java.util.UUID

data class NuclearSession(
    val id: String = UUID.randomUUID().toString(),
    val startTimeMillis: Long = 0L,
    val endTimeMillis: Long = 0L,
    val startElapsedRealtime: Long = 0L,
    val durationMillis: Long = 0L,
    val status: NuclearSessionStatus = NuclearSessionStatus.INACTIVE,
    val createdAt: Long = System.currentTimeMillis(),
    val blockedCountAtStart: Int = 0,
    val enabledCategories: Set<com.zenith.focus.domain.model.ContentCategory> = com.zenith.focus.domain.model.ContentCategory.values().toSet()
) {
    /**
     * Determines whether Nuclear Mode is currently actively enforced.
     * Uses both monotonic elapsedRealtime and wall-clock time to prevent clock tampering.
     */
    fun isCurrentlyActive(
        nowWallClock: Long = System.currentTimeMillis(),
        nowElapsedRealtime: Long = android.os.SystemClock.elapsedRealtime()
    ): Boolean {
        return remainingMillis(nowWallClock, nowElapsedRealtime) > 0L
    }

    fun remainingMillis(
        nowWallClock: Long = System.currentTimeMillis(),
        nowElapsedRealtime: Long = android.os.SystemClock.elapsedRealtime()
    ): Long {
        if (status != NuclearSessionStatus.ACTIVE) return 0L
        // A valid elapsed timer stays authoritative even at zero. Falling back at zero
        // would extend a completed session if the wall clock moved backwards.
        if (durationMillis > 0L && startElapsedRealtime > 0L && nowElapsedRealtime >= startElapsedRealtime) {
            return (durationMillis - (nowElapsedRealtime - startElapsedRealtime)).coerceAtLeast(0L)
        }
        return (endTimeMillis - nowWallClock).coerceAtLeast(0L)
    }

    /**
     * Progress of the active session from 0.0 to 1.0.
     */
    fun progressFraction(
        nowWallClock: Long = System.currentTimeMillis(),
        nowElapsedRealtime: Long = android.os.SystemClock.elapsedRealtime()
    ): Float {
        if (status != NuclearSessionStatus.ACTIVE || durationMillis <= 0L) return 0f
        val remaining = remainingMillis(nowWallClock, nowElapsedRealtime)
        val elapsed = (durationMillis - remaining).coerceAtLeast(0L)
        return (elapsed.toFloat() / durationMillis.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Re-anchors monotonic hardware clock reference and remaining duration across phone reboots
     * to eliminate system date/time manipulation bypasses.
     */
    fun reanchorAfterReboot(
        newElapsedRealtime: Long,
        remainingDurationMillis: Long,
        newStartTimeMillis: Long = System.currentTimeMillis()
    ): NuclearSession {
        val duration = remainingDurationMillis.coerceAtLeast(0L)
        return this.copy(
            startTimeMillis = newStartTimeMillis,
            endTimeMillis = newStartTimeMillis + duration,
            startElapsedRealtime = newElapsedRealtime,
            durationMillis = duration
        )
    }
}
