package com.wackearl.hauto.action

import com.wackearl.hauto.text.XmlTextSource
import com.wackearl.hauto.config.EntitySelectionConfigBuilder
import com.wackearl.hauto.config.MenuConfigTreeBuilder
import com.wackearl.hauto.config.SelectedEntity
import com.wackearl.hauto.model.DummyMenuFactory
import com.wackearl.hauto.model.MenuItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class ActionDispatcherTest {

    private val texts = XmlTextSource()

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
        var monoNowMs = 100_000L
        val dispatcher = ActionDispatcher(
            tree = DummyMenuFactory(texts).create(),
            texts = texts,
            debouncer = ActionDebouncer(windowMs = 4_000L),
            clock = clock,
            monotonicMs = { monoNowMs },
        )

        val first = dispatcher.dispatchPlay(DummyMenuFactory.ACTION_GARAGE_LIGHT_ON)
        assertTrue(first is ActionDispatcher.DispatchResult.Success)
        first as ActionDispatcher.DispatchResult.Success
        assertEquals("Garage light on", first.title)
        assertEquals("triggered 14:32", first.subtitle)

        monoNowMs += 1_000L
        val second = dispatcher.dispatchPlay(DummyMenuFactory.ACTION_GARAGE_LIGHT_ON)
        assertTrue(second is ActionDispatcher.DispatchResult.Debounced)

        monoNowMs += 4_000L
        clock.advanceSeconds(60)
        val third = dispatcher.dispatchPlay(DummyMenuFactory.ACTION_GARAGE_LIGHT_ON)
        assertTrue(third is ActionDispatcher.DispatchResult.Success)
        assertEquals("triggered 14:33", (third as ActionDispatcher.DispatchResult.Success).subtitle)
    }

    @Test
    fun dispatchPlayWithConfiguredTreeReturnsWhitelistedHaAction() {
        val config = EntitySelectionConfigBuilder(texts).buildConfig(
            listOf(SelectedEntity("light.example_lamp", "light", "Lamp")),
        )!!
        val tree = MenuConfigTreeBuilder(texts).build(config = config, isConfigured = true, showTestTab = false)
        val firstAction = tree.allItems().filterIsInstance<MenuItem.ActionItem>().first()

        val dispatcher = ActionDispatcher(texts = texts, tree = tree, monotonicMs = { 10_000L })
        val result = dispatcher.dispatchPlay(firstAction.id)
        assertTrue(result is ActionDispatcher.DispatchResult.HaAction)
        result as ActionDispatcher.DispatchResult.HaAction
        assertEquals("light", result.target.domain)
        assertEquals("turn_on", result.target.service)
        assertEquals("light.example_lamp", result.target.entityId)

        // Direct entity_id injection must be rejected
        val injected = dispatcher.dispatchPlay("light.example_lamp")
        assertTrue(injected is ActionDispatcher.DispatchResult.Error)
    }

    @Test
    fun dispatchPlayRejectsUnknownIdsAndFolders() {
        val dispatcher = ActionDispatcher(texts = texts, tree = DummyMenuFactory(texts).create())

        val unknown = dispatcher.dispatchPlay("injected_domain.service")
        assertTrue(unknown is ActionDispatcher.DispatchResult.Error)
        assertEquals(ActionDispatcher.ERROR_UNKNOWN_ITEM, (unknown as ActionDispatcher.DispatchResult.Error).errorCode)

        val folder = dispatcher.dispatchPlay(DummyMenuFactory.TAB_GARAGE)
        assertTrue(folder is ActionDispatcher.DispatchResult.Error)
        assertEquals(ActionDispatcher.ERROR_NOT_PLAYABLE, (folder as ActionDispatcher.DispatchResult.Error).errorCode)
    }

    @Test
    fun dispatchPlaySimulatesErrorForTestErrorEntry() {
        val dispatcher = ActionDispatcher(texts = texts, tree = DummyMenuFactory(texts).create())
        val result = dispatcher.dispatchPlay(DummyMenuFactory.TEST_ACTION_ERROR)

        assertTrue(result is ActionDispatcher.DispatchResult.Error)
        assertEquals(ActionDispatcher.ERROR_SIMULATED, (result as ActionDispatcher.DispatchResult.Error).errorCode)
    }

    @Test
    fun recordFolderBrowseCountsRepeatedFiresForTriggerFolderOnly() {
        val clock = MutableClock(Instant.parse("2026-12-17T13:32:05Z")) // 14:32:05 CET
        val dispatcher = ActionDispatcher(texts = texts, tree = DummyMenuFactory(texts).create(), clock = clock)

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
        assertTrue(infoResult is ActionDispatcher.DispatchResult.StatusInfo)
        assertEquals(
            "onLoadChildren: 2x (14:32:08)",
            (infoResult as ActionDispatcher.DispatchResult.StatusInfo).subtitle,
        )
    }
}
