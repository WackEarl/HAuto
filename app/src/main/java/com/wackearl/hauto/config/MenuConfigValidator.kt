package com.wackearl.hauto.config

import com.wackearl.hauto.model.BrowseTree
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

sealed interface MenuConfigResult {
    data class Valid(val config: MenuConfig) : MenuConfigResult
    data class Invalid(val errors: List<String>) : MenuConfigResult {
        val message: String get() = errors.joinToString("\n")
    }
}

object MenuConfigValidator {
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

    fun parseAndValidate(rawJson: String): MenuConfigResult {
        if (rawJson.isBlank()) {
            return MenuConfigResult.Invalid(listOf("Menü-Konfiguration ist leer."))
        }
        val parsed = try {
            json.decodeFromString<MenuConfig>(rawJson)
        } catch (e: SerializationException) {
            return MenuConfigResult.Invalid(listOf("Ungültiges JSON: " + (e.message ?: "Syntaxfehler")))
        } catch (e: IllegalArgumentException) {
            return MenuConfigResult.Invalid(listOf("Ungültiges JSON: " + (e.message ?: "Formatfehler")))
        }
        return validate(parsed)
    }

    fun encode(config: MenuConfig): String = json.encodeToString(config)

    fun validate(config: MenuConfig): MenuConfigResult {
        val errors = mutableListOf<String>()

        if (config.tabs.isEmpty()) {
            errors += "Mindestens ein Tab erforderlich."
        }
        if (config.tabs.size > BrowseTree.MAX_ROOT_TABS) {
            errors += "Maximal " + BrowseTree.MAX_ROOT_TABS + " Tabs erlaubt (gefunden: " + config.tabs.size + ")."
        }

        config.tabs.forEachIndexed { tabIdx, tab ->
            val tabPath = "Tab #" + (tabIdx + 1)
            if (tab.title.isBlank()) {
                errors += "$tabPath: Titel darf nicht leer sein."
            }
            if (tab.items.isEmpty()) {
                errors += "$tabPath ('" + tab.title + "'): Tab enthält keine Einträge."
            }
            tab.items.forEachIndexed { itemIdx, entry ->
                validateEntry(
                    entry = entry,
                    path = "$tabPath ('" + tab.title + "') -> Eintrag #" + (itemIdx + 1),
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
            errors += "$path ('" + entry.title + "'): Maximale Verschachtelungstiefe ($MAX_DEPTH_UNDER_TAB unter einem Tab) überschritten."
            return
        }
        if (entry.title.isBlank()) {
            errors += "$path: Titel darf nicht leer sein."
        }

        val kindCount = listOfNotNull(entry.action, entry.status, entry.items).size
        if (kindCount != 1) {
            errors += "$path ('" + entry.title + "'): Genau eines von action, status oder items muss gesetzt sein."
            return
        }

        entry.action?.let { validateAction(it, "$path ('" + entry.title + "')", errors) }
        entry.status?.let { validateStatus(it, "$path ('" + entry.title + "')", errors) }
        entry.items?.let { children ->
            if (children.isEmpty()) {
                errors += "$path ('" + entry.title + "'): Unterordner darf nicht leer sein."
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
            errors += "$path: 'toggle' ist nicht erlaubt (bitte getrennte an/aus-Einträge verwenden)."
            return
        }

        val allowedServices = ALLOWED_ACTION_SERVICES[domain]
        if (allowedServices == null) {
            errors += "$path: Domain '" + action.domain + "' ist nicht erlaubt."
            return
        }
        if (service !in allowedServices) {
            errors += "$path: Service '$domain.$service' ist nicht erlaubt."
        }
        if (!ENTITY_ID_REGEX.matches(entityId)) {
            errors += "$path: Ungültige entity_id '" + action.entityId + "'."
            return
        }
        val entityDomain = entityId.substringBefore('.')
        if (entityDomain != domain) {
            errors += "$path: entity_id '" + action.entityId + "' passt nicht zur Domain '$domain'."
        }
    }

    private fun validateStatus(
        status: StatusConfig,
        path: String,
        errors: MutableList<String>,
    ) {
        val entityId = status.entityId.trim().lowercase()
        if (!ENTITY_ID_REGEX.matches(entityId)) {
            errors += "$path: Ungültige Status-entity_id '" + status.entityId + "'."
            return
        }
        val domain = entityId.substringBefore('.')
        if (domain !in ALLOWED_STATUS_DOMAINS) {
            errors += "$path: Status-Domain '$domain' ist nicht erlaubt."
        }
    }

    const val MAX_DEPTH_UNDER_TAB: Int = 2
}
