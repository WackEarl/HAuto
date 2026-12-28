package com.wackearl.hauto.config

import com.wackearl.hauto.R
import com.wackearl.hauto.text.TextSource
import com.wackearl.hauto.model.BrowseTree
import com.wackearl.hauto.model.ContentStyle
import com.wackearl.hauto.model.DummyMenuFactory
import com.wackearl.hauto.model.HaActionTarget
import com.wackearl.hauto.model.HaStatusTarget
import com.wackearl.hauto.model.MenuIcon
import com.wackearl.hauto.model.MenuItem
import java.security.MessageDigest

class MenuConfigTreeBuilder(private val texts: TextSource) {

    fun build(
        config: MenuConfig?,
        isConfigured: Boolean,
        showTestTab: Boolean,
    ): BrowseTree {
        val tabs = mutableListOf<MenuItem.Folder>()

        if (!isConfigured || config == null || config.tabs.isEmpty()) {
            tabs += MenuItem.Folder(
                id = SETUP_TAB_ID,
                title = "HAuto",
                icon = MenuIcon.GARAGE,
                contentStyle = ContentStyle.LIST,
                children = listOf(
                    MenuItem.StatusItem(
                        id = SETUP_INFO_ID,
                        title = texts.get(R.string.setup_title),
                        subtitle = texts.get(R.string.setup_subtitle),
                        icon = MenuIcon.STATUS,
                    ),
                ),
            )
        } else {
            config.tabs.forEachIndexed { tabIndex, tab ->
                val tabId = "cfg_t$tabIndex"
                val children = tab.items.mapIndexed { itemIndex, entry ->
                    buildEntry(entry = entry, pathKey = "t${tabIndex}_i$itemIndex")
                }
                tabs += MenuItem.Folder(
                    id = tabId,
                    title = tab.title,
                    icon = pickTabIcon(tab),
                    contentStyle = ContentStyle.LIST,
                    children = children,
                )
            }
        }

        if (showTestTab && tabs.size < BrowseTree.MAX_ROOT_TABS) {
            tabs += DummyMenuFactory(texts).createTestTab()
        }

        return BrowseTree.create(tabs)
    }

    private fun buildEntry(entry: MenuEntryConfig, pathKey: String): MenuItem {
        entry.action?.let { action ->
            val domain = action.domain.trim().lowercase()
            val service = action.service.trim().lowercase()
            val entityId = action.entityId.trim().lowercase()
            val mediaId = "cfg_a_${shortHash("$pathKey|$domain|$service|$entityId")}"
            val icon = when (service) {
                "turn_off" -> MenuIcon.POWER_OFF
                "turn_on" -> if (domain == "scene" || domain == "script") MenuIcon.ACTION else MenuIcon.POWER_ON
                else -> MenuIcon.ACTION
            }
            return MenuItem.ActionItem(
                id = mediaId,
                title = entry.title,
                subtitle = null,
                icon = icon,
                groupTitle = entry.groupTitle,
                actionId = mediaId,
                haTarget = HaActionTarget(
                    domain = domain,
                    service = service,
                    entityId = entityId,
                ),
            )
        }

        entry.status?.let { status ->
            val entityId = status.entityId.trim().lowercase()
            val mediaId = "cfg_s_${shortHash("$pathKey|$entityId")}"
            return MenuItem.StatusItem(
                id = mediaId,
                title = entry.title,
                subtitle = texts.get(R.string.status_loading),
                icon = MenuIcon.SENSOR,
                groupTitle = entry.groupTitle,
                haTarget = HaStatusTarget(
                    entityId = entityId,
                    valueMap = status.map,
                    unit = status.unit,
                    deviceClass = status.deviceClass,
                ),
            )
        }

        val folderId = "cfg_f_${shortHash("$pathKey|${entry.title}")}"
        val children = entry.items.orEmpty().mapIndexed { idx, child ->
            buildEntry(entry = child, pathKey = "${pathKey}_c$idx")
        }
        return MenuItem.Folder(
            id = folderId,
            title = entry.title,
            icon = MenuIcon.FOLDER_TRIGGER,
            groupTitle = entry.groupTitle,
            contentStyle = ContentStyle.LIST,
            children = children,
        )
    }

    private fun pickTabIcon(tab: MenuTabConfig): MenuIcon {
        val lower = tab.title.lowercase()
        return when {
            lower.contains("status") -> MenuIcon.STATUS
            lower.contains("szen") || lower.contains("scene") -> MenuIcon.ACTION
            lower.contains("test") -> MenuIcon.TEST
            tab.items.all { it.status != null } -> MenuIcon.STATUS
            else -> MenuIcon.GARAGE
        }
    }

    private fun shortHash(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val SETUP_TAB_ID = "hauto_setup_tab"
        const val SETUP_INFO_ID = "hauto_setup_info"
    }
}
