package com.wackearl.hauto.action

import java.util.concurrent.ConcurrentHashMap

class ActionDebouncer(
    private val windowMs: Long = DEFAULT_WINDOW_MS,
) {
    private val lastTriggeredMs = ConcurrentHashMap<String, Long>()

    init {
        require(windowMs >= 0L) { "Debounce window must be non-negative" }
    }

    fun tryAcquire(actionId: String, nowMs: Long): AcquireResult {
        var result: AcquireResult = AcquireResult.Allowed
        lastTriggeredMs.compute(actionId) { _, previous ->
            if (previous != null && nowMs >= previous && (nowMs - previous) < windowMs) {
                result = AcquireResult.Debounced(remainingMs = windowMs - (nowMs - previous))
                previous
            } else {
                result = AcquireResult.Allowed
                nowMs
            }
        }
        return result
    }

    sealed interface AcquireResult {
        data object Allowed : AcquireResult
        data class Debounced(val remainingMs: Long) : AcquireResult
    }

    companion object {
        const val DEFAULT_WINDOW_MS: Long = 4_000L
    }
}
