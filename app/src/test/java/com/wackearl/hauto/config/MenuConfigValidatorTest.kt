package com.wackearl.hauto.config

import com.wackearl.hauto.text.XmlTextSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuConfigValidatorTest {

    private val texts = XmlTextSource()
    private val validator = MenuConfigValidator(texts)

    @Test
    fun validConfigParsesAndRoundTrips() {
        val raw = """
            {
              "tabs": [
                {
                  "title": "Switches",
                  "items": [
                    {
                      "title": "Hall light on",
                      "action": { "domain": "light", "service": "turn_on", "entity_id": "light.hallway" }
                    },
                    {
                      "title": "Hall light off",
                      "action": { "domain": "light", "service": "turn_off", "entity_id": "light.hallway" }
                    }
                  ]
                },
                {
                  "title": "Status",
                  "items": [
                    {
                      "title": "Front door",
                      "status": { "entity_id": "binary_sensor.front_door", "map": { "on": "open", "off": "closed" } }
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val parsed = validator.parseAndValidate(raw)
        assertTrue(parsed is MenuConfigResult.Valid)
        val config = (parsed as MenuConfigResult.Valid).config

        val encoded = MenuConfigValidator.encode(config)
        val reparsed = validator.parseAndValidate(encoded)
        assertEquals(MenuConfigResult.Valid(config), reparsed)
    }

    @Test
    fun toggleServiceIsRejected() {
        val raw = """
            {
              "tabs": [{
                "title": "Switches",
                "items": [{
                  "title": "Light",
                  "action": { "domain": "light", "service": "toggle", "entity_id": "light.example" }
                }]
              }]
            }
        """.trimIndent()

        val result = validator.parseAndValidate(raw)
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
            val result = validator.validate(config)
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
        val result = validator.validate(MenuConfig(tabs))
        assertTrue(result is MenuConfigResult.Invalid)
        assertTrue((result as MenuConfigResult.Invalid).message.contains("At most 4 tabs"))
    }

    @Test
    fun malformedJsonIsRejected() {
        val result = validator.parseAndValidate("{ not valid json")
        assertTrue(result is MenuConfigResult.Invalid)
        assertTrue((result as MenuConfigResult.Invalid).message.contains("Invalid JSON"))
    }

    @Test
    fun entityDomainMismatchIsRejected() {
        val config = MenuConfig(
            tabs = listOf(
                MenuTabConfig(
                    title = "Switches",
                    items = listOf(
                        MenuEntryConfig(
                            title = "Mismatch",
                            action = ActionConfig("light", "turn_on", "switch.other"),
                        ),
                    ),
                ),
            ),
        )
        val result = validator.validate(config)
        assertTrue(result is MenuConfigResult.Invalid)
    }
}
