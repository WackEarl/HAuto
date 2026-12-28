package com.wackearl.hauto.config

import com.wackearl.hauto.text.XmlTextSource
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusFormatterTest {

    private val texts = XmlTextSource()
    private val formatter = StatusFormatter(texts)

    @Test
    fun binarySensorUsesDeviceClassAwareLabels() {
        assertEquals("open", formatter.format("on", "binary_sensor", deviceClass = "door"))
        assertEquals("closed", formatter.format("off", "binary_sensor", deviceClass = "garage_door"))
        assertEquals("open", formatter.format("on", "binary_sensor", deviceClass = "window"))
        assertEquals("motion", formatter.format("on", "binary_sensor", deviceClass = "motion"))
        assertEquals("quiet", formatter.format("off", "binary_sensor", deviceClass = "occupancy"))
        assertEquals("on", formatter.format("on", "binary_sensor", deviceClass = null))
        assertEquals("off", formatter.format("off", "binary_sensor", deviceClass = null))
    }

    @Test
    fun sensorAppendsUnitAndHandlesUnavailable() {
        assertEquals("120 cm", formatter.format("120", "sensor", unit = "cm"))
        assertEquals("42", formatter.format("42", "sensor", unit = null))
        assertEquals("unavailable", formatter.format("unavailable", "sensor", unit = "cm"))
        assertEquals("unknown", formatter.format("unknown", "binary_sensor", deviceClass = "door"))
    }

    @Test
    fun customMapOverridesDefault() {
        val map = mapOf("on" to "ringing", "off" to "quiet")
        assertEquals("ringing", formatter.format("on", "binary_sensor", customMap = map))
        assertEquals("quiet", formatter.format("off", "binary_sensor", customMap = map))
    }

    @Test
    fun germanResourcesKeepTheGermanLabels() {
        val german = StatusFormatter(XmlTextSource("values-de"))
        assertEquals("offen", german.format("on", "binary_sensor", deviceClass = "door"))
        assertEquals("nicht verfügbar", german.format("unavailable", "sensor"))
    }
}
