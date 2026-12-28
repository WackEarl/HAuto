package com.wackearl.hauto.config

import androidx.annotation.StringRes
import com.wackearl.hauto.R
import com.wackearl.hauto.text.TextSource
enum class PickerDomain(
    val haDomain: String,
    @StringRes val labelRes: Int,
    val defaultEnabled: Boolean,
) {
    LIGHT("light", R.string.domain_light, true),
    SWITCH("switch", R.string.domain_switch, true),
    INPUT_BOOLEAN("input_boolean", R.string.domain_input_boolean, true),
    SCENE("scene", R.string.domain_scene, true),
    SCRIPT("script", R.string.domain_script, true),
    SENSOR("sensor", R.string.domain_sensor, false),
    BINARY_SENSOR("binary_sensor", R.string.domain_binary_sensor, false),
    ;

    companion object {
        private val byHaDomain = entries.associateBy { it.haDomain }

        fun fromHaDomain(domain: String): PickerDomain? = byHaDomain[domain.lowercase()]

        fun defaultFilterSet(): Set<PickerDomain> =
            entries.filter { it.defaultEnabled }.toSet()
    }
}

data class HaEntitySummary(
    val entityId: String,
    val domain: String,
    val friendlyName: String,
    val state: String,
    val deviceClass: String? = null,
    val unit: String? = null,
) {
    val isUnavailableOrUnknown: Boolean
        get() = state.equals("unavailable", ignoreCase = true) ||
            state.equals("unknown", ignoreCase = true)
}

data class SelectedEntity(
    val entityId: String,
    val domain: String,
    val displayTitle: String,
    val deviceClass: String? = null,
    val unit: String? = null,
)

data class PickerRow(
    val entityId: String,
    val domain: String,
    val displayTitle: String,
    val subtitle: String,
    val isSelected: Boolean,
    val selectedIndex: Int,
    val selectedCount: Int,
)

class EntityPickerFilter(private val texts: TextSource) {
    private val statusFormatter = StatusFormatter(texts)

    fun filter(
        allEntities: List<HaEntitySummary>,
        selected: List<SelectedEntity>,
        query: String,
        activeDomains: Set<PickerDomain>,
        onlySelected: Boolean,
        hideUnavailable: Boolean = true,
    ): List<PickerRow> {
        val cleanQuery = query.trim().lowercase()
        val byId = allEntities.associateBy { it.entityId }
        val selectedIds = selected.map { it.entityId }.toSet()
        val allowedDomainStrings = activeDomains.map { it.haDomain }.toSet()

        val pinnedRows = selected.mapIndexedNotNull { index, sel ->
            val live = byId[sel.entityId]
            val matchesQuery = cleanQuery.isEmpty() ||
                sel.displayTitle.lowercase().contains(cleanQuery) ||
                sel.entityId.lowercase().contains(cleanQuery) ||
                (live?.friendlyName?.lowercase()?.contains(cleanQuery) == true)
            if (!matchesQuery) {
                null
            } else {
                val stateLabel = if (live != null) {
                    statusFormatter.format(
                        rawState = live.state,
                        domain = live.domain,
                        deviceClass = live.deviceClass ?: sel.deviceClass,
                        unit = live.unit ?: sel.unit,
                    )
                } else {
                    texts.get(R.string.picker_state_saved)
                }
                PickerRow(
                    entityId = sel.entityId,
                    domain = sel.domain,
                    displayTitle = sel.displayTitle,
                    subtitle = "${sel.entityId} · $stateLabel",
                    isSelected = true,
                    selectedIndex = index,
                    selectedCount = selected.size,
                )
            }
        }

        if (onlySelected) return pinnedRows

        val unselectedRows = allEntities
            .asSequence()
            .filter { it.entityId !in selectedIds }
            .filter { it.domain in MenuConfigValidator.ALLOWED_PICKER_DOMAINS }
            .filter { !hideUnavailable || !it.isUnavailableOrUnknown }
            .filter { it.domain in allowedDomainStrings }
            .filter { entity ->
                cleanQuery.isEmpty() ||
                    entity.friendlyName.lowercase().contains(cleanQuery) ||
                    entity.entityId.lowercase().contains(cleanQuery)
            }
            .sortedWith(
                compareBy<HaEntitySummary>(
                    { PickerDomain.fromHaDomain(it.domain)?.ordinal ?: Int.MAX_VALUE },
                    { it.friendlyName.lowercase() },
                    { it.entityId },
                ),
            )
            .map { entity ->
                val stateLabel = statusFormatter.format(
                    rawState = entity.state,
                    domain = entity.domain,
                    deviceClass = entity.deviceClass,
                    unit = entity.unit,
                )
                PickerRow(
                    entityId = entity.entityId,
                    domain = entity.domain,
                    displayTitle = entity.friendlyName,
                    subtitle = "${entity.entityId} · $stateLabel",
                    isSelected = false,
                    selectedIndex = -1,
                    selectedCount = selected.size,
                )
            }
            .toList()

        return pinnedRows + unselectedRows
    }

    companion object {
        fun moveUp(selected: List<SelectedEntity>, index: Int): List<SelectedEntity> {
            if (index <= 0 || index >= selected.size) return selected
            val copy = selected.toMutableList()
            val item = copy.removeAt(index)
            copy.add(index - 1, item)
            return copy
        }

        fun moveDown(selected: List<SelectedEntity>, index: Int): List<SelectedEntity> {
            if (index < 0 || index >= selected.lastIndex) return selected
            val copy = selected.toMutableList()
            val item = copy.removeAt(index)
            copy.add(index + 1, item)
            return copy
        }
    }
}

class EntitySelectionConfigBuilder(private val texts: TextSource) {
    private val statusFormatter = StatusFormatter(texts)

    fun buildConfig(selected: List<SelectedEntity>): MenuConfig? {
        if (selected.isEmpty()) return null

        val switchEntries = mutableListOf<MenuEntryConfig>()
        val sceneEntries = mutableListOf<MenuEntryConfig>()
        val statusEntries = mutableListOf<MenuEntryConfig>()

        for (item in selected) {
            val domain = item.domain.trim().lowercase()
            val title = item.displayTitle.trim().ifEmpty { item.entityId }
            when (domain) {
                "light", "switch", "input_boolean" -> {
                    switchEntries += MenuEntryConfig(
                        title = texts.get(R.string.entry_title_on, title),
                        action = ActionConfig(
                            domain = domain,
                            service = "turn_on",
                            entityId = item.entityId,
                        ),
                        groupTitle = title,
                    )
                    switchEntries += MenuEntryConfig(
                        title = texts.get(R.string.entry_title_off, title),
                        action = ActionConfig(
                            domain = domain,
                            service = "turn_off",
                            entityId = item.entityId,
                        ),
                        groupTitle = title,
                    )
                }

                "scene", "script" -> {
                    sceneEntries += MenuEntryConfig(
                        title = title,
                        action = ActionConfig(
                            domain = domain,
                            service = "turn_on",
                            entityId = item.entityId,
                        ),
                    )
                }

                "sensor", "binary_sensor" -> {
                    val map = if (domain == "binary_sensor") {
                        statusFormatter.defaultBinarySensorMap(item.deviceClass)
                    } else {
                        emptyMap()
                    }
                    statusEntries += MenuEntryConfig(
                        title = title,
                        status = StatusConfig(
                            entityId = item.entityId,
                            map = map,
                            unit = item.unit,
                            deviceClass = item.deviceClass,
                        ),
                    )
                }
            }
        }

        val tabs = mutableListOf<MenuTabConfig>()
        if (switchEntries.isNotEmpty()) {
            tabs += MenuTabConfig(title = texts.get(R.string.tab_switches), items = switchEntries)
        }
        if (sceneEntries.isNotEmpty()) {
            tabs += MenuTabConfig(title = texts.get(R.string.tab_scenes), items = sceneEntries)
        }
        if (statusEntries.isNotEmpty()) {
            tabs += MenuTabConfig(title = texts.get(R.string.tab_status), items = statusEntries)
        }

        return if (tabs.isEmpty()) null else MenuConfig(tabs = tabs)
    }

    fun extractSelections(config: MenuConfig?): List<SelectedEntity> {
        if (config == null) return emptyList()
        val seen = LinkedHashMap<String, SelectedEntity>()

        fun visit(entries: List<MenuEntryConfig>) {
            for (entry in entries) {
                entry.action?.let { action ->
                    val id = action.entityId.trim().lowercase()
                    if (id !in seen) {
                        val baseTitle = entry.groupTitle?.trim().takeUnless { it.isNullOrEmpty() }
                            ?: stripSwitchSuffix(action.domain, entry.title)
                        seen[id] = SelectedEntity(
                            entityId = id,
                            domain = action.domain.trim().lowercase(),
                            displayTitle = baseTitle.ifEmpty { id },
                        )
                    }
                }
                entry.status?.let { status ->
                    val id = status.entityId.trim().lowercase()
                    if (id !in seen) {
                        seen[id] = SelectedEntity(
                            entityId = id,
                            domain = id.substringBefore('.'),
                            displayTitle = entry.title.trim().ifEmpty { id },
                            deviceClass = status.deviceClass,
                            unit = status.unit,
                        )
                    }
                }
                entry.items?.let { visit(it) }
            }
        }

        config.tabs.forEach { visit(it.items) }
        return seen.values.toList()
    }

    /** Only switchable entries carry the on/off suffix that [buildConfig] appends. */
    private fun stripSwitchSuffix(domain: String, title: String): String {
        if (domain.trim().lowercase() !in SWITCH_DOMAINS) return title.trim()
        return title
            .removeSuffix(texts.get(R.string.entry_title_on, ""))
            .removeSuffix(texts.get(R.string.entry_title_off, ""))
            .trim()
    }

    private companion object {
        val SWITCH_DOMAINS = setOf("light", "switch", "input_boolean")
    }
}
