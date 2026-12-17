package com.wackearl.hauto.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuConfigValidatorTest {

    @Test
    fun validConfigParsesAndRoundTrips() {
        val raw = """
            {
              "tabs": [
                {
                  "title": "Schalten",
                  "items": [
                    {
                      "title": "Flurlicht an",
                      "action": { "domain": "light", "service": "turn_on", "entity_id": "light.hallway" }
                    },
                    {
                      "title": "Flurlicht aus",
                      "action": { "domain": "light", "service": "turn_off", "entity_id": "light.hallway" }
                    }
                  ]
                },
                {
                  "title": "Status",
                  "items": [
                    {
                      "title": "Haustür",
                      "status": { "entity_id": "binary_sensor.front_door", "map": { "on": "offen", "off": "zu" } }
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val parsed = MenuConfigValidator.parseAndValidate(raw)
        assertTrue(parsed is MenuConfigResult.Valid)
        val config = (parsed as MenuConfigResult.Valid).config

        val encoded = MenuConfigValidator.encode(config)
        val reparsed = MenuConfigValidator.parseAndValidate(encoded)
        assertEquals(MenuConfigResult.Valid(config), reparsed)
    }

    @Test
    fun toggleServiceIsRejected() {
        val raw = """
            {
              "tabs": [{
                "title": "Schalten",
                "items": [{
                  "title": "Licht",
                  "action": { "domain": "light", "service": "toggle", "entity_id": "light.example" }
                }]
              }]
            }
        """.trimIndent()

        val result = MenuConfigValidator.parseAndValidate(raw)
        assertTrue(result is MenuConfigResult.Invalid)
        assertTrue((result as MenuConfigResult.Invalid).message.contains("toggle", ignoreCase = true))
    }

    @Test
    fun forbiddenDomainsAreRejected() {
        val forbidden = listOf(
            "lock" to "unlock",
            "alarm_control_panel" to "alarm_disarm",
            "cover" to "open_cover",
            "climate" to "set_temperature",
            "button" to "press",
        )
        for ((domain, service) in forbidden) {
            val config = MenuConfig(
                tabs = listOf(
                    MenuTabConfig(
                        title = "Test",
                        items = listOf(
                            MenuEntryConfig(
                                title = "Forbidden",
                                action = ActionConfig(domain = domain, service = service, entityId = "$domain.test_item"),
                            ),
                        ),
                    ),
                ),
            )
            val result = MenuConfigValidator.validate(config)
            assertTrue("Domain $domain must be rejected", result is MenuConfigResult.Invalid)
        }
    }

    @Test
    fun moreThanFourTabsIsRejected() {
        val tabs = (1..5).map { idx ->
            MenuTabConfig(
                title = "Tab $idx",
                items = listOf(
                    MenuEntryConfig(
                        title = "Scene $idx",
                        action = ActionConfig("scene", "turn_on", "scene.s$idx"),
                    ),
                ),
            )
        }
        val result = MenuConfigValidator.validate(MenuConfig(tabs))
        assertTrue(result is MenuConfigResult.Invalid)
        assertTrue((result as MenuConfigResult.Invalid).message.contains("Maximal 4 Tabs"))
    }

    @Test
    fun malformedJsonIsRejected() {
        val result = MenuConfigValidator.parseAndValidate("{ not valid json")
        assertTrue(result is MenuConfigResult.Invalid)
        assertTrue((result as MenuConfigResult.Invalid).message.contains("Ungültiges JSON"))
    }

    @Test
    fun entityDomainMismatchIsRejected() {
        val config = MenuConfig(
            tabs = listOf(
                MenuTabConfig(
                    title = "Schalten",
                    items = listOf(
                        MenuEntryConfig(
                            title = "Mismatch",
                            action = ActionConfig("light", "turn_on", "switch.other"),
                        ),
                    ),
                ),
            ),
        )
        val result = MenuConfigValidator.validate(config)
        assertTrue(result is MenuConfigResult.Invalid)
    }
}
