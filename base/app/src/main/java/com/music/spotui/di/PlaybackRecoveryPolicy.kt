package com.music.spotui.di

import kotlin.math.min

object PlaybackRecoveryPolicy {
    enum class Action { RETRY_SAME_URL, RE_RESOLVE_STREAM, BACKOFF_AND_RETRY, FALLBACK_NEXT_SOURCE, STOP_AND_REPORT }
    data class Decision(val action: Action, val delayMs: Long = 0L)

    fun decide(
        httpStatusCode: Int?,
        isNetworkError: Boolean,
        isDecoderError: Boolean,
        attempt: Int,
        maxAttempts: Int = 3,
    ): Decision {
        if (attempt >= maxAttempts || isDecoderError) return Decision(Action.FALLBACK_NEXT_SOURCE)
        return when (httpStatusCode) {
            401, 403, 410 -> Decision(Action.RE_RESOLVE_STREAM, delayMs = 150L)
            429 -> Decision(Action.BACKOFF_AND_RETRY, delayMs = backoffMs(attempt, 2_000L, 30_000L))
            in 500..599 -> Decision(Action.RETRY_SAME_URL, delayMs = backoffMs(attempt, 600L, 8_000L))
            400, 404, 451 -> Decision(Action.FALLBACK_NEXT_SOURCE)
            else -> if (isNetworkError) Decision(Action.RETRY_SAME_URL, delayMs = backoffMs(attempt, 500L, 6_000L))
            else Decision(Action.STOP_AND_REPORT)
        }
    }

    private fun backoffMs(attempt: Int, baseMs: Long, capMs: Long): Long =
        min(capMs, baseMs shl attempt.coerceIn(0, 6))
}
