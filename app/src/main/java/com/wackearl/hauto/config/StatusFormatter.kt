package com.wackearl.hauto.config

import com.wackearl.hauto.R
import com.wackearl.hauto.text.TextSource
class StatusFormatter(private val texts: TextSource) {

    fun format(
        rawState: String?,
        domain: String,
        deviceClass: String? = null,
        unit: String? = null,
        customMap: Map<String, String> = emptyMap(),
    ): String {
        val state = rawState?.trim().orEmpty()
        if (state.isEmpty()) return "–"
        if (state.equals("unavailable", ignoreCase = true)) return texts.get(R.string.state_unavailable)
        if (state.equals("unknown", ignoreCase = true)) return texts.get(R.string.state_unknown)

        customMap[state]?.let { return it }
        customMap[state.lowercase()]?.let { return it }

        if (domain == "binary_sensor") {
            return formatBinarySensor(state.lowercase(), deviceClass?.lowercase())
        }

        val cleanUnit = unit?.trim().orEmpty()
        return if (cleanUnit.isNotEmpty()) "$state $cleanUnit" else state
    }

    fun defaultBinarySensorMap(deviceClass: String?): Map<String, String> {
        val (on, off) = when (deviceClass?.lowercase()) {
            "door", "garage_door", "opening", "window" -> R.string.state_open to R.string.state_closed
            "motion", "occupancy", "presence" -> R.string.state_motion to R.string.state_quiet
            "sound", "vibration" -> R.string.state_active to R.string.state_quiet
            else -> R.string.state_on to R.string.state_off
        }
        return mapOf("on" to texts.get(on), "off" to texts.get(off))
    }

    private fun formatBinarySensor(state: String, deviceClass: String?): String {
        val map = defaultBinarySensorMap(deviceClass)
        return map[state] ?: state
    }
}
