package com.wackearl.hauto.network

import com.wackearl.hauto.config.HaEntitySummary
import com.wackearl.hauto.config.MenuConfigValidator
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeToSequence
import java.io.InputStream

object HaStatesStreamParser {

    @Serializable
    internal data class MinimalHaState(
        @SerialName("entity_id") val entityId: String = "",
        val state: String = "",
        val attributes: MinimalHaAttributes = MinimalHaAttributes(),
    )

    @Serializable
    internal data class MinimalHaAttributes(
        @SerialName("friendly_name") val friendlyName: String? = null,
        @SerialName("device_class") val deviceClass: String? = null,
        @SerialName("unit_of_measurement") val unitOfMeasurement: String? = null,
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    /**
     * Streams GET /api/states JSON and retains only the minimal fields required for
     * allowed picker domains so large installations (~3000+ entities) stay low-memory.
     */
    @OptIn(ExperimentalSerializationApi::class)
    fun parseAllowedStates(input: InputStream): List<HaEntitySummary> {
        val result = ArrayList<HaEntitySummary>(256)
        json.decodeToSequence<MinimalHaState>(input).forEach { raw ->
            val entityId = raw.entityId.trim().lowercase()
            val dotIdx = entityId.indexOf('.')
            if (dotIdx <= 0 || dotIdx >= entityId.lastIndex) return@forEach
            val domain = entityId.substring(0, dotIdx)
            if (domain !in MenuConfigValidator.ALLOWED_PICKER_DOMAINS) return@forEach

            result += HaEntitySummary(
                entityId = entityId,
                domain = domain,
                friendlyName = raw.attributes.friendlyName?.trim().takeUnless { it.isNullOrEmpty() } ?: entityId,
                state = raw.state.trim(),
                deviceClass = raw.attributes.deviceClass?.trim()?.takeUnless { it.isEmpty() },
                unit = raw.attributes.unitOfMeasurement?.trim()?.takeUnless { it.isEmpty() },
            )
        }
        return result
    }

    fun parseSingleState(rawJson: String): HaEntitySummary? {
        val raw = json.decodeFromString<MinimalHaState>(rawJson)
        val entityId = raw.entityId.trim().lowercase()
        val dotIdx = entityId.indexOf('.')
        if (dotIdx <= 0 || dotIdx >= entityId.lastIndex) return null
        val domain = entityId.substring(0, dotIdx)
        return HaEntitySummary(
            entityId = entityId,
            domain = domain,
            friendlyName = raw.attributes.friendlyName?.trim().takeUnless { it.isNullOrEmpty() } ?: entityId,
            state = raw.state.trim(),
            deviceClass = raw.attributes.deviceClass?.trim()?.takeUnless { it.isEmpty() },
            unit = raw.attributes.unitOfMeasurement?.trim()?.takeUnless { it.isEmpty() },
        )
    }
}
