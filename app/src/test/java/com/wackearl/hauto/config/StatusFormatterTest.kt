package com.wackearl.hauto.config

import org.junit.Assert.assertEquals
import org.junit.Test

class StatusFormatterTest {

    @Test
    fun binarySensorUsesDeviceClassAwareGermanLabels() {
        assertEquals("offen", StatusFormatter.format("on", "binary_sensor", deviceClass = "door"))
        assertEquals("zu", StatusFormatter.format("off", "binary_sensor", deviceClass = "garage_door"))
        assertEquals("offen", StatusFormatter.format("on", "binary_sensor", deviceClass = "window"))
        assertEquals("Bewegung", StatusFormatter.format("on", "binary_sensor", deviceClass = "motion"))
        assertEquals("ruhig", StatusFormatter.format("off", "binary_sensor", deviceClass = "occupancy"))
        assertEquals("an", StatusFormatter.format("on", "binary_sensor", deviceClass = null))
        assertEquals("aus", StatusFormatter.format("off", "binary_sensor", deviceClass = null))
    }

    @Test
    fun sensorAppendsUnitAndHandlesUnavailable() {
        assertEquals("120 cm", StatusFormatter.format("120", "sensor", unit = "cm"))
        assertEquals("42", StatusFormatter.format("42", "sensor", unit = null))
        assertEquals("nicht verfügbar", StatusFormatter.format("unavailable", "sensor", unit = "cm"))
        assertEquals("unbekannt", StatusFormatter.format("unknown", "binary_sensor", deviceClass = "door"))
    }

    @Test
    fun customMapOverridesDefault() {
        val map = mapOf("on" to "klingelt", "off" to "ruhig")
        assertEquals("klingelt", StatusFormatter.format("on", "binary_sensor", customMap = map))
        assertEquals("ruhig", StatusFormatter.format("off", "binary_sensor", customMap = map))
    }
}
