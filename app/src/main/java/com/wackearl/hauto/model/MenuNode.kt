package com.wackearl.hauto.model

enum class ContentStyle {
    LIST,
    GRID,
    CATEGORY_LIST,
    CATEGORY_GRID,
}

enum class MenuIcon {
    GARAGE,
    STATUS,
    TEST,
    POWER_ON,
    POWER_OFF,
    SENSOR,
    FOLDER_TRIGGER,
    ACTION,
}

data class HaActionTarget(
    val domain: String,
    val service: String,
    val entityId: String,
)

data class HaStatusTarget(
    val entityId: String,
    val valueMap: Map<String, String> = emptyMap(),
    val unit: String? = null,
    val deviceClass: String? = null,
)

sealed interface MenuItem {
    val id: String
    val title: String
    val subtitle: String?
    val icon: MenuIcon
    val groupTitle: String?

    data class Folder(
        override val id: String,
        override val title: String,
        override val subtitle: String? = null,
        override val icon: MenuIcon,
        override val groupTitle: String? = null,
        val triggerOnBrowse: Boolean = false,
        val contentStyle: ContentStyle = ContentStyle.LIST,
        val children: List<MenuItem>,
    ) : MenuItem

    data class ActionItem(
        override val id: String,
        override val title: String,
        override val subtitle: String? = null,
        override val icon: MenuIcon,
        override val groupTitle: String? = null,
        val actionId: String,
        val haTarget: HaActionTarget? = null,
    ) : MenuItem

    data class StatusItem(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        override val icon: MenuIcon,
        override val groupTitle: String? = null,
        val haTarget: HaStatusTarget? = null,
    ) : MenuItem
}
