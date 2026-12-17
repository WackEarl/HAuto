package com.wackearl.hauto.config

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MenuConfig(
    val tabs: List<MenuTabConfig>,
)

@Serializable
data class MenuTabConfig(
    val title: String,
    val items: List<MenuEntryConfig>,
)

@Serializable
data class MenuEntryConfig(
    val title: String,
    val action: ActionConfig? = null,
    val status: StatusConfig? = null,
    val items: List<MenuEntryConfig>? = null,
    @SerialName("group_title") val groupTitle: String? = null,
)

@Serializable
data class ActionConfig(
    val domain: String,
    val service: String,
    @SerialName("entity_id") val entityId: String,
)

@Serializable
data class StatusConfig(
    @SerialName("entity_id") val entityId: String,
    val map: Map<String, String> = emptyMap(),
    val unit: String? = null,
    @SerialName("device_class") val deviceClass: String? = null,
)
