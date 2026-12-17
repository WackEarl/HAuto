package com.wackearl.hauto.action

import com.wackearl.hauto.model.DummyMenuFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class ActionDispatcherTest {

    private class MutableClock(
        private var currentInstant: Instant,
        private val zoneId: ZoneId = ZoneId.of("Europe/Berlin"),
    ) : Clock() {
        override fun getZone(): ZoneId = zoneId
        override fun withZone(zone: ZoneId): Clock = MutableClock(currentInstant, zone)
        override fun instant(): Instant = currentInstant
        fun advanceSeconds(seconds: Long) {
            currentInstant = currentInstant.plusSeconds(seconds)
        }
    }

    @Test
    fun dispatchPlayFormatsTimestampAndDebouncesRepeatTaps() {
        val clock = MutableClock(Instant.parse("2026-12-17T13:32:05Z")) // 14:32:05 CET
        var monotonic = 0L
        val dispatcher = ActionDispatcher(
            tree = DummyMenuFactory.create(),
            debouncer = ActionDebouncer(windowMs = 4_000L),
            clock = clock,
            monotonicMs = { monotonic },
        )

        val first = dispatcher.dispatchPlay(DummyMenuFactory.ACTION_GARAGE_LIGHT_ON)
        assertTrue(first is ActionDispatcher.DispatchResult.Success)
        first as ActionDispatcher.DispatchResult.Success
        assertEquals("Garagenlicht an", first.title)
        assertEquals("ausgelöst 14:32", first.subtitle)

        clock.advanceSeconds(1)
        monotonic += 1_000L
        val second = dispatcher.dispatchPlay(DummyMenuFactory.ACTION_GARAGE_LIGHT_ON)
        assertTrue(second is ActionDispatcher.DispatchResult.Debounced)

        clock.advanceSeconds(60)
        monotonic += 60_000L
        val third = dispatcher.dispatchPlay(DummyMenuFactory.ACTION_GARAGE_LIGHT_ON)
        assertTrue(third is ActionDispatcher.DispatchResult.Success)
        assertEquals("ausgelöst 14:33", (third as ActionDispatcher.DispatchResult.Success).subtitle)
    }

    @Test
    fun debounceIgnoresWallClockJumps() {
        val clock = MutableClock(Instant.parse("2026-12-17T13:32:05Z"))
        var monotonic = 0L
        val dispatcher = ActionDispatcher(
            tree = DummyMenuFactory.create(),
            debouncer = ActionDebouncer(windowMs = 4_000L),
            clock = clock,
            monotonicMs = { monotonic },
        )

        assertTrue(dispatcher.dispatchPlay(DummyMenuFactory.ACTION_GARAGE_LIGHT_ON) is ActionDispatcher.DispatchResult.Success)

        // Wall clock jumps forward (e.g. time sync), but only 1 s really passed.
        clock.advanceSeconds(3_600)
        monotonic += 1_000L
        assertTrue(dispatcher.dispatchPlay(DummyMenuFactory.ACTION_GARAGE_LIGHT_ON) is ActionDispatcher.DispatchResult.Debounced)
    }

    @Test
    fun dispatchPlayRejectsUnknownIdsAndFolders() {
        val dispatcher = ActionDispatcher(tree = DummyMenuFactory.create())

        val unknown = dispatcher.dispatchPlay("injected_domain.service")
        assertTrue(unknown is ActionDispatcher.DispatchResult.Error)
        assertEquals(ActionDispatcher.ERROR_UNKNOWN_ITEM, (unknown as ActionDispatcher.DispatchResult.Error).errorCode)

        val folder = dispatcher.dispatchPlay(DummyMenuFactory.TAB_GARAGE)
        assertTrue(folder is ActionDispatcher.DispatchResult.Error)
        assertEquals(ActionDispatcher.ERROR_NOT_PLAYABLE, (folder as ActionDispatcher.DispatchResult.Error).errorCode)
    }

    @Test
    fun dispatchPlaySimulatesErrorForTestErrorEntry() {
        val dispatcher = ActionDispatcher(tree = DummyMenuFactory.create())
        val result = dispatcher.dispatchPlay(DummyMenuFactory.TEST_ACTION_ERROR)

        assertTrue(result is ActionDispatcher.DispatchResult.Error)
        assertEquals(ActionDispatcher.ERROR_SIMULATED, (result as ActionDispatcher.DispatchResult.Error).errorCode)
    }

    @Test
    fun recordFolderBrowseCountsRepeatedFiresForTriggerFolderOnly() {
        val clock = MutableClock(Instant.parse("2026-12-17T13:32:05Z")) // 14:32:05 CET
        val dispatcher = ActionDispatcher(tree = DummyMenuFactory.create(), clock = clock)

        assertNull(dispatcher.recordFolderBrowse(DummyMenuFactory.TAB_GARAGE))
        assertNull(dispatcher.recordFolderBrowse("unknown_folder"))

        val first = dispatcher.recordFolderBrowse(DummyMenuFactory.TEST_FOLDER_TRIGGER)
        assertNotNull(first)
        assertEquals(1, first!!.count)
        assertEquals("onLoadChildren: 1x (14:32:05)", first.formatSubtitle())

        clock.advanceSeconds(3)
        val second = dispatcher.recordFolderBrowse(DummyMenuFactory.TEST_FOLDER_TRIGGER)
        assertNotNull(second)
        assertEquals(2, second!!.count)
        assertEquals("onLoadChildren: 2x (14:32:08)", second.formatSubtitle())

        val infoResult = dispatcher.dispatchPlay(DummyMenuFactory.TEST_FOLDER_TRIGGER_INFO)
        assertTrue(infoResult is ActionDispatcher.DispatchResult.Success)
        assertEquals(
            "onLoadChildren: 2x (14:32:08)",
            (infoResult as ActionDispatcher.DispatchResult.Success).subtitle,
        )
    }
}
