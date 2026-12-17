package com.wackearl.hauto.action

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionDebouncerTest {

    @Test
    fun debouncesRepeatedCallsWithinWindowAndAllowsAfterExpiry() {
        val debouncer = ActionDebouncer(windowMs = 4_000L)

        assertEquals(ActionDebouncer.AcquireResult.Allowed, debouncer.tryAcquire("light_on", 10_000L))

        val second = debouncer.tryAcquire("light_on", 11_500L)
        assertTrue(second is ActionDebouncer.AcquireResult.Debounced)
        assertEquals(2_500L, (second as ActionDebouncer.AcquireResult.Debounced).remainingMs)

        assertEquals(ActionDebouncer.AcquireResult.Allowed, debouncer.tryAcquire("light_on", 14_000L))
    }

    @Test
    fun differentActionsAreDebouncedIndependently() {
        val debouncer = ActionDebouncer(windowMs = 4_000L)

        assertEquals(ActionDebouncer.AcquireResult.Allowed, debouncer.tryAcquire("light_on", 1_000L))
        assertEquals(ActionDebouncer.AcquireResult.Allowed, debouncer.tryAcquire("light_off", 1_100L))
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeWindowIsRejected() {
        ActionDebouncer(windowMs = -1L)
    }
}
