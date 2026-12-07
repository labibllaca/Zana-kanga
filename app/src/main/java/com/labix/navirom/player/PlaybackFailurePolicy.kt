package com.labix.navirom.player

/**
 * Error classification and retry/stall rules for streamed playback.
 * Pure functions so the behaviour is unit tested without a MediaPlayer.
 */
internal enum class PlaybackFailureKind {
    /** State-machine noise that must not interrupt playback (e.g. -38). */
    IGNORED,

    /** Network/IO/timeout: retry the same track, do not blacklist it. */
    TRANSIENT,

    /** Decode/format problem: retrying cannot help. */
    FATAL
}

internal object PlaybackFailurePolicy {
    const val MAX_RETRIES = 3

    /** Position frozen this long while "playing" -> show buffering. */
    const val STALL_BUFFERING_MS = 4_000L

    /** Position frozen this long -> treat the stream as failed and retry. */
    const val STALL_FAILURE_MS = 15_000L

    // MediaPlayer error constants, inlined so this object is JVM-testable.
    private const val MEDIA_ERROR_UNKNOWN = 1
    private const val MEDIA_ERROR_SERVER_DIED = 100
    private const val MEDIA_ERROR_INVALID_OPERATION = -38

    private const val MEDIA_ERROR_IO = -1004
    private const val MEDIA_ERROR_MALFORMED = -1007
    private const val MEDIA_ERROR_UNSUPPORTED = -1010
    private const val MEDIA_ERROR_TIMED_OUT = -110

    fun classify(what: Int, extra: Int): PlaybackFailureKind = when {
        what == MEDIA_ERROR_INVALID_OPERATION || extra == MEDIA_ERROR_INVALID_OPERATION -> PlaybackFailureKind.IGNORED
        extra == MEDIA_ERROR_MALFORMED || extra == MEDIA_ERROR_UNSUPPORTED -> PlaybackFailureKind.FATAL
        extra == MEDIA_ERROR_IO || extra == MEDIA_ERROR_TIMED_OUT -> PlaybackFailureKind.TRANSIENT
        what == MEDIA_ERROR_SERVER_DIED -> PlaybackFailureKind.TRANSIENT
        what == MEDIA_ERROR_UNKNOWN -> PlaybackFailureKind.TRANSIENT
        else -> PlaybackFailureKind.TRANSIENT
    }

    /** Delay before retry number [attempt] (1-based): 500 ms, 2 s, 5 s. */
    fun retryDelayMs(attempt: Int): Long = when {
        attempt <= 1 -> 500L
        attempt == 2 -> 2_000L
        else -> 5_000L
    }

    fun hasAttemptsLeft(attemptsUsed: Int): Boolean = attemptsUsed < MAX_RETRIES

    /** Last retry should try the alternative server before giving up. */
    fun shouldTryOtherHost(attemptsUsed: Int): Boolean = attemptsUsed >= MAX_RETRIES

    fun stallState(frozenForMs: Long): StallState = when {
        frozenForMs >= STALL_FAILURE_MS -> StallState.FAILED
        frozenForMs >= STALL_BUFFERING_MS -> StallState.BUFFERING
        else -> StallState.HEALTHY
    }

    enum class StallState { HEALTHY, BUFFERING, FAILED }
}
