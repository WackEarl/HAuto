package com.wackearl.hauto.config

import com.wackearl.hauto.model.MenuItem
import com.wackearl.hauto.network.HaStatesStreamParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class EntityPickerModelTest {

    @Test
    fun selectionBuildsValidatedConfigAndRoundTrips() {
        val selected = listOf(
            SelectedEntity("light.example_lamp", "light", "Flurlicht"),
            SelectedEntity("switch.example_plug", "switch", "Steckdose"),
            SelectedEntity("scene.evening", "scene", "Abend"),
            SelectedEntity("binary_sensor.example_door", "binary_sensor", "Haustür", deviceClass = "door"),
            SelectedEntity("sensor.example_dist", "sensor", "Abstand", unit = "cm"),
        )

        val config = EntitySelectionConfigBuilder.buildConfig(selected)
        assertNotNull(config)
        val validation = MenuConfigValidator.validate(config!!)
        assertTrue(validation is MenuConfigResult.Valid)

        assertEquals(listOf("Schalten", "Szenen", "Status"), config.tabs.map { it.title })
        val switchTitles = config.tabs[0].items.map { it.title }
        assertEquals(listOf("Flurlicht an", "Flurlicht aus", "Steckdose an", "Steckdose aus"), switchTitles)
        assertEquals(listOf("Abend"), config.tabs[1].items.map { it.title })
        assertEquals("offen", config.tabs[2].items[0].status?.map?.get("on"))
        assertEquals("zu", config.tabs[2].items[0].status?.map?.get("off"))
        assertEquals("cm", config.tabs[2].items[1].status?.unit)

        val encoded = MenuConfigValidator.encode(config)
        val reparsed = (MenuConfigValidator.parseAndValidate(encoded) as MenuConfigResult.Valid).config
        val restored = EntitySelectionConfigBuilder.extractSelections(reparsed)
        assertEquals(selected.map { it.entityId }, restored.map { it.entityId })
        assertEquals(selected.map { it.displayTitle }, restored.map { it.displayTitle })
    }

    @Test
    fun treeBuilderGeneratesOpaqueIdsAndHandlesUnconfiguredAndTestTab() {
        val unconfigured = MenuConfigTreeBuilder.build(
            config = null,
            isConfigured = false,
            showTestTab = false,
        )
        assertEquals(1, unconfigured.tabs.size)
        assertEquals("In der HAuto-App einrichten", unconfigured.tabs[0].children[0].title)

        val withTestTab = MenuConfigTreeBuilder.build(
            config = null,
            isConfigured = false,
            showTestTab = true,
        )
        assertEquals(2, withTestTab.tabs.size)
        assertEquals("Test", withTestTab.tabs[1].title)

        val config = EntitySelectionConfigBuilder.buildConfig(
            listOf(SelectedEntity("light.example_lamp", "light", "Lampe")),
        )!!
        val tree = MenuConfigTreeBuilder.build(config = config, isConfigured = true, showTestTab = false)
        val actions = tree.allItems().filterIsInstance<MenuItem.ActionItem>()
        assertEquals(2, actions.size)
        assertTrue(actions.none { it.id.contains("light.example_lamp") })
    }

    @Test
    fun filterPinsSelectedHidesUnavailableAndSupportsReorder() {
        val entities = listOf(
            HaEntitySummary("light.a", "light", "Alpha Light", "off"),
            HaEntitySummary("light.dead", "light", "Dead Light", "unavailable"),
            HaEntitySummary("sensor.temp", "sensor", "Temp", "21.5", unit = "°C"),
            HaEntitySummary("switch.b", "switch", "Beta Switch", "on"),
        )
        val selected = listOf(
            SelectedEntity("switch.b", "switch", "Mein Schalter"),
            SelectedEntity("light.a", "light", "Alpha Light"),
        )

        val defaultDomains = PickerDomain.defaultFilterSet()
        assertFalse(PickerDomain.SENSOR in defaultDomains)
        assertFalse(PickerDomain.BINARY_SENSOR in defaultDomains)

        val rows = EntityPickerFilter.filter(
            allEntities = entities,
            selected = selected,
            query = "",
            activeDomains = defaultDomains,
            onlySelected = false,
            hideUnavailable = true,
        )
        assertEquals(listOf("switch.b", "light.a"), rows.map { it.entityId })
        assertTrue(rows.all { it.isSelected })

        val moved = EntityPickerFilter.moveUp(selected, 1)
        assertEquals(listOf("light.a", "switch.b"), moved.map { it.entityId })
        val movedBack = EntityPickerFilter.moveDown(moved, 0)
        assertEquals(listOf("switch.b", "light.a"), movedBack.map { it.entityId })
    }

    @Test
    fun streamsAndFiltersThreeThousandEntitiesQuickly() {
        val domains = listOf(
            "light", "switch", "input_boolean", "scene", "script",
            "sensor", "binary_sensor", "lock", "climate", "cover", "automation",
        )
        val sb = StringBuilder(400_000)
        sb.append('[')
        for (i in 0 until 3_000) {
            if (i > 0) sb.append(',')
            val domain = domains[i % domains.size]
            val state = if (i % 15 == 0) "unavailable" else if (domain == "sensor") "${i % 100}" else "off"
            sb.append(
                """{"entity_id":"$domain.entity_$i","state":"$state","last_changed":"2026-12-17T00:00:00Z","attributes":{"friendly_name":"Entity $i ($domain)","device_class":"door","unit_of_measurement":"cm","extra_blob":"unused_payload_$i"}}""",
            )
        }
        sb.append(']')
        val payloadBytes = sb.toString().toByteArray(Charsets.UTF_8)

        val startMs = System.nanoTime() / 1_000_000L
        val parsed = HaStatesStreamParser.parseAllowedStates(ByteArrayInputStream(payloadBytes))
        val filtered = EntityPickerFilter.filter(
            allEntities = parsed,
            selected = emptyList(),
            query = "entity 44",
            activeDomains = PickerDomain.entries.toSet(),
            onlySelected = false,
            hideUnavailable = true,
        )
        val elapsedMs = (System.nanoTime() / 1_000_000L) - startMs

        assertTrue("Forbidden domains must be dropped", parsed.none { it.domain in setOf("lock", "climate", "cover", "automation") })
        assertTrue("Should retain allowed entities", parsed.size in 1800..2000)
        assertTrue("Search should match Entity 44*", filtered.any { it.entityId == "light.entity_44" })
        assertTrue("3000-entity parse + filter took ${elapsedMs}ms (limit 3000ms)", elapsedMs < 3_000L)
    }
}
