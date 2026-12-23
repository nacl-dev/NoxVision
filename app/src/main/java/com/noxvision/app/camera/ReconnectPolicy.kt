package com.noxvision.app.camera

/**
 * Decides whether and when a lost stream is opened again. Only streams that had shown a picture
 * are retried: if the first attempt fails, the error itself is what the user needs to see.
 */
class ReconnectPolicy(private val delaysMs: List<Long> = DEFAULT_DELAYS_MS) {
    private var armed = false
    private var liveSince = 0L

    /** Number of the running retry, 0 while the stream works. */
    var attempt = 0
        private set

    /** The user connected or disconnected: earlier drops no longer count. */
    fun reset() {
        armed = false
        attempt = 0
        liveSince = 0L
    }

    fun onLive(nowMs: Long) {
        armed = true
        liveSince = nowMs
    }

    /** Waiting time before the next attempt, or null to give up and show the error. */
    fun onLost(nowMs: Long): Long? {
        if (!armed) return null
        // A picture that lasted means the last retry worked; a flapping one keeps counting.
        if (liveSince > 0L && nowMs - liveSince >= STABLE_AFTER_MS) attempt = 0
        liveSince = 0L
        val delay = delaysMs.getOrNull(attempt)
        if (delay == null) reset() else attempt++
        return delay
    }

    companion object {
        val DEFAULT_DELAYS_MS = listOf(1_000L, 2_000L, 4_000L, 8_000L, 15_000L, 15_000L)
        const val STABLE_AFTER_MS = 10_000L
    }
}
