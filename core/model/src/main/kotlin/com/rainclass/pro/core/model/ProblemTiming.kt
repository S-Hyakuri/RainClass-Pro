package com.rainclass.pro.core.model

import kotlin.math.ceil

/**
 * Pure domain clock & deadline helpers ported cleanly from YuketangStudio's
 * verified server-clock timing model.
 */
object ProblemTiming {
    /** Normalizes epoch timestamps that may arrive in seconds or milliseconds. */
    fun normalizeTimestampMs(raw: Long?): Long? {
        if (raw == null || raw <= 0L) return null
        return if (raw < 10_000_000_000L) raw * 1000L else raw
    }

    /** Computes deadline epoch ms from unlock timestamp and time limit in seconds. Null means unlimited. */
    fun deadlineFromLimitMs(unlockedAtMs: Long, limitSeconds: Int): Long? {
        if (limitSeconds <= 0) return null
        return unlockedAtMs + limitSeconds * 1000L
    }

    /** Computes remaining seconds against server clock (localNow + serverClockOffsetMs). */
    fun remainingSeconds(
        deadlineMs: Long?,
        localNowMs: Long = System.currentTimeMillis(),
        serverClockOffsetMs: Long = 0L,
    ): Int {
        if (deadlineMs == null) return Int.MAX_VALUE
        val serverNow = localNowMs + serverClockOffsetMs
        val diff = deadlineMs - serverNow
        if (diff <= 0L) return 0
        return ceil(diff / 1000.0).toInt()
    }

    fun isExpired(
        deadlineMs: Long?,
        localNowMs: Long = System.currentTimeMillis(),
        serverClockOffsetMs: Long = 0L,
    ): Boolean {
        if (deadlineMs == null) return false
        return remainingSeconds(deadlineMs, localNowMs, serverClockOffsetMs) <= 0
    }

    fun formatCountdown(seconds: Int): String {
        if (seconds <= 0) return "已截止"
        if (seconds == Int.MAX_VALUE) return "不限时"
        val mm = seconds / 60
        val ss = seconds % 60
        return "%02d:%02d".format(mm, ss)
    }
}
