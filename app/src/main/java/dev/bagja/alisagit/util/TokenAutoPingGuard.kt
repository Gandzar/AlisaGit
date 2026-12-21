package dev.bagja.alisagit.util

/**
 * Prevents spamming GitHub API during silent token validation pings.
 * Enforces a minimum 30-second cooldown between requests.
 */
object TokenAutoPingGuard {
    const val DEFAULT_COOLDOWN_MS = 30_000L

    @Volatile
    private var lastPingTimestampMs: Long = 0L

    fun shouldPing(nowMs: Long, cooldownMs: Long = DEFAULT_COOLDOWN_MS): Boolean {
        val last = lastPingTimestampMs
        if (last == 0L) return true
        return (nowMs - last) >= cooldownMs
    }

    fun markPinged(nowMs: Long) {
        lastPingTimestampMs = nowMs
    }

    fun canPingFrom(lastPingMs: Long, nowMs: Long, cooldownMs: Long = DEFAULT_COOLDOWN_MS): Boolean {
        if (lastPingMs == 0L) return true
        return (nowMs - lastPingMs) >= cooldownMs
    }

    fun resetForTest() {
        lastPingTimestampMs = 0L
    }
}
