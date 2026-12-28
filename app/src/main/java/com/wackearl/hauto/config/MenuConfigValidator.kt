package com.wackearl.hauto.config

import com.wackearl.hauto.R
import com.wackearl.hauto.text.TextSource
import com.wackearl.hauto.model.BrowseTree
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

sealed interface MenuConfigResult {
    data class Valid(val config: MenuConfig) : MenuConfigResult
    data class Invalid(val errors: List<String>) : MenuConfigResult {
        val message: String get() = errors.joinToString("\n")
    }
}

class MenuConfigValidator(private val texts: TextSource) {

    fun parseAndValidate(rawJson: String): MenuConfigResult {
        if (rawJson.isBlank()) {
            return MenuConfigResult.Invalid(listOf(texts.get(R.string.error_config_empty)))
        }
        val parsed = try {
            json.decodeFromString<MenuConfig>(rawJson)
        } catch (e: SerializationException) {
            return MenuConfigResult.Invalid(listOf(texts.get(R.string.error_invalid_json, e.message ?: texts.get(R.string.error_syntax))))
        } catch (e: IllegalArgumentException) {
            return MenuConfigResult.Invalid(listOf(texts.get(R.string.error_invalid_json, e.message ?: texts.get(R.string.error_format))))
        }
        return validate(parsed)
    }

    fun validate(config: MenuConfig): MenuConfigResult {
        val errors = mutableListOf<String>()

        if (config.tabs.isEmpty()) {
            errors += texts.get(R.string.error_no_tab)
        }
        if (config.tabs.size > BrowseTree.MAX_ROOT_TABS) {
            errors += texts.get(R.string.error_max_tabs, BrowseTree.MAX_ROOT_TABS, config.tabs.size)
        }

        config.tabs.forEachIndexed { tabIdx, tab ->
            val tabPath = "Tab #" + (tabIdx + 1)
            if (tab.title.isBlank()) {
                errors += texts.get(R.string.error_title_empty, tabPath)
            }
            if (tab.items.isEmpty()) {
                errors += texts.get(R.string.error_tab_empty, tabPath, tab.title)
            }
            tab.items.forEachIndexed { itemIdx, entry ->
                validateEntry(
                    entry = entry,
                    path = texts.get(R.string.error_path_entry, tabPath, tab.title, itemIdx + 1),
                    depthUnderTab = 1,
                    errors = errors,
                )
            }
        }

        return if (errors.isEmpty()) {
            MenuConfigResult.Valid(config)
        } else {
            MenuConfigResult.Invalid(errors)
        }
    }

    private fun validateEntry(
        entry: MenuEntryConfig,
        path: String,
        depthUnderTab: Int,
        errors: MutableList<String>,
    ) {
        if (depthUnderTab > MAX_DEPTH_UNDER_TAB) {
            errors += texts.get(R.string.error_max_depth, path, entry.title, MAX_DEPTH_UNDER_TAB)
            return
        }
        if (entry.title.isBlank()) {
            errors += texts.get(R.string.error_title_empty, path)
        }

        val kindCount = listOfNotNull(entry.action, entry.status, entry.items).size
        if (kindCount != 1) {
            errors += texts.get(R.string.error_one_kind, path, entry.title)
            return
        }

        entry.action?.let { validateAction(it, "$path ('" + entry.title + "')", errors) }
        entry.status?.let { validateStatus(it, "$path ('" + entry.title + "')", errors) }
        entry.items?.let { children ->
            if (children.isEmpty()) {
                errors += texts.get(R.string.error_folder_empty, path, entry.title)
            }
            children.forEachIndexed { idx, child ->
                validateEntry(
                    entry = child,
                    path = "$path ('" + entry.title + "') -> #" + (idx + 1),
                    depthUnderTab = depthUnderTab + 1,
                    errors = errors,
                )
            }
        }
    }

    private fun validateAction(
        action: ActionConfig,
        path: String,
        errors: MutableList<String>,
    ) {
        val domain = action.domain.trim().lowercase()
        val service = action.service.trim().lowercase()
        val entityId = action.entityId.trim().lowercase()

        if (service.contains("toggle")) {
            errors += texts.get(R.string.error_toggle, path)
            return
        }

        val allowedServices = ALLOWED_ACTION_SERVICES[domain]
        if (allowedServices == null) {
            errors += texts.get(R.string.error_domain_not_allowed, path, action.domain)
            return
        }
        if (service !in allowedServices) {
            errors += texts.get(R.string.error_service_not_allowed, path, "$domain.$service")
        }
        if (!ENTITY_ID_REGEX.matches(entityId)) {
            errors += texts.get(R.string.error_entity_id, path, action.entityId)
            return
        }
        val entityDomain = entityId.substringBefore('.')
        if (entityDomain != domain) {
            errors += texts.get(R.string.error_entity_domain, path, action.entityId, domain)
        }
    }

    private fun validateStatus(
        status: StatusConfig,
        path: String,
        errors: MutableList<String>,
    ) {
        val entityId = status.entityId.trim().lowercase()
        if (!ENTITY_ID_REGEX.matches(entityId)) {
            errors += texts.get(R.string.error_status_entity_id, path, status.entityId)
            return
        }
        val domain = entityId.substringBefore('.')
        if (domain !in ALLOWED_STATUS_DOMAINS) {
            errors += texts.get(R.string.error_status_domain, path, domain)
        }
    }

    companion object {
    val ALLOWED_ACTION_SERVICES: Map<String, Set<String>> = mapOf(
        "light" to setOf("turn_on", "turn_off"),
        "switch" to setOf("turn_on", "turn_off"),
        "input_boolean" to setOf("turn_on", "turn_off"),
        "scene" to setOf("turn_on"),
        "script" to setOf("turn_on"),
    )

    val ALLOWED_STATUS_DOMAINS: Set<String> = setOf("sensor", "binary_sensor")

    val ALLOWED_PICKER_DOMAINS: Set<String> =
        ALLOWED_ACTION_SERVICES.keys + ALLOWED_STATUS_DOMAINS

    private val ENTITY_ID_REGEX = Regex("^[a-z0-9_]+\\.[a-z0-9_]+$")

    private val json = Json {
        ignoreUnknownKeys = false
        prettyPrint = true
        encodeDefaults = false
    }

    fun encode(config: MenuConfig): String = json.encodeToString(config)

    const val MAX_DEPTH_UNDER_TAB: Int = 2
    }
}
