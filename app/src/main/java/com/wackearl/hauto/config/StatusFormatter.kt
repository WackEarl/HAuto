package com.wackearl.hauto.config

object StatusFormatter {

    fun format(
        rawState: String?,
        domain: String,
        deviceClass: String? = null,
        unit: String? = null,
        customMap: Map<String, String> = emptyMap(),
    ): String {
        val state = rawState?.trim().orEmpty()
        if (state.isEmpty()) return "–"
        if (state.equals("unavailable", ignoreCase = true)) return "nicht verfügbar"
        if (state.equals("unknown", ignoreCase = true)) return "unbekannt"

        customMap[state]?.let { return it }
        customMap[state.lowercase()]?.let { return it }

        if (domain == "binary_sensor") {
            return formatBinarySensor(state.lowercase(), deviceClass?.lowercase())
        }

        val cleanUnit = unit?.trim().orEmpty()
        return if (cleanUnit.isNotEmpty()) "$state $cleanUnit" else state
    }

    fun defaultBinarySensorMap(deviceClass: String?): Map<String, String> {
        return when (deviceClass?.lowercase()) {
            "door", "garage_door", "opening", "window" -> mapOf("on" to "offen", "off" to "zu")
            "motion", "occupancy", "presence" -> mapOf("on" to "Bewegung", "off" to "ruhig")
            "sound", "vibration" -> mapOf("on" to "aktiv", "off" to "ruhig")
            else -> mapOf("on" to "an", "off" to "aus")
        }
    }

    private fun formatBinarySensor(state: String, deviceClass: String?): String {
        val map = defaultBinarySensorMap(deviceClass)
        return map[state] ?: state
    }
}
