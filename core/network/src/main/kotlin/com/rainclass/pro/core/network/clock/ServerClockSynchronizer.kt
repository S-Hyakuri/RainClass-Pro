package com.rainclass.pro.core.network.clock

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Calibrates `serverClockOffsetMs` from HTTP `Date` response headers on same-origin
 * Rain Classroom API calls so problem deadlines stay accurate even when local device time drifts.
 */
class ServerClockSynchronizer {
    private val lock = Any()
    private var hasSynced = false
    private val _offsetMs = MutableStateFlow(0L)
    val offsetMs: StateFlow<Long> = _offsetMs.asStateFlow()

    fun recordHttpDateHeader(
        httpDateHeader: String?,
        requestSentAtMs: Long,
        responseReceivedAtMs: Long,
    ): Long? {
        if (httpDateHeader.isNullOrBlank()) return null
        val serverTimeMs = parseHttpDateMs(httpDateHeader) ?: return null
        val localMidpointMs = (requestSentAtMs + responseReceivedAtMs) / 2L
        val sampleOffset = serverTimeMs - localMidpointMs

        synchronized(lock) {
            val next = if (!hasSynced || abs(sampleOffset - _offsetMs.value) > LARGE_DRIFT_SNAP_MS) {
                hasSynced = true
                sampleOffset
            } else {
                (_offsetMs.value * 0.7 + sampleOffset * 0.3).roundToLong()
            }
            _offsetMs.value = next
            return next
        }
    }

    fun serverNowMs(localNowMs: Long = System.currentTimeMillis()): Long = localNowMs + _offsetMs.value

    companion object {
        private const val LARGE_DRIFT_SNAP_MS = 5_000L

        fun parseHttpDateMs(raw: String): Long? = runCatching {
            ZonedDateTime.parse(raw.trim(), DateTimeFormatter.RFC_1123_DATE_TIME)
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
    }
}
