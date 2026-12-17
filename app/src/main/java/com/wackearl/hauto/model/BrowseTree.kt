package com.wackearl.hauto.model

class BrowseTree private constructor(
    val tabs: List<MenuItem.Folder>,
    private val byId: Map<String, MenuItem>,
) {
    fun childrenOf(parentId: String): List<MenuItem>? {
        if (parentId == ROOT_ID) return tabs
        val node = byId[parentId] as? MenuItem.Folder ?: return null
        return node.children
    }

    fun findById(id: String): MenuItem? = byId[id]

    fun allItems(): Collection<MenuItem> = byId.values

    companion object {
        const val ROOT_ID: String = "hauto_root"
        const val MAX_ROOT_TABS: Int = 4
        const val MAX_DEPTH: Int = 3

        fun create(tabs: List<MenuItem.Folder>): BrowseTree {
            require(tabs.isNotEmpty()) { "Browse tree must have at least one root tab" }
            require(tabs.size <= MAX_ROOT_TABS) {
                "Browse tree root must have at most $MAX_ROOT_TABS tabs, got ${tabs.size}"
            }

            val index = LinkedHashMap<String, MenuItem>()
            index[ROOT_ID] = MenuItem.Folder(
                id = ROOT_ID,
                title = "HAuto",
                icon = MenuIcon.GARAGE,
                children = tabs,
            )

            fun visit(item: MenuItem, depth: Int) {
                require(depth <= MAX_DEPTH) {
                    "Browse tree exceeds max depth $MAX_DEPTH at item '${item.id}'"
                }
                require(item.id.isNotBlank()) { "Media item id must not be blank" }
                require(item.title.isNotBlank()) { "Media item '${item.id}' title must not be blank" }
                require(!index.containsKey(item.id)) {
                    "Duplicate media item id '${item.id}'"
                }
                if (item is MenuItem.ActionItem) {
                    require(item.actionId.isNotBlank()) {
                        "ActionItem '${item.id}' actionId must not be blank"
                    }
                    require(!item.actionId.lowercase().contains("toggle")) {
                        "Toggle actions are forbidden; use separate on/off entries ('${item.actionId}')"
                    }
                }
                index[item.id] = item
                if (item is MenuItem.Folder) {
                    item.children.forEach { child -> visit(child, depth + 1) }
                }
            }

            tabs.forEach { tab -> visit(tab, depth = 1) }
            index.remove(ROOT_ID)
            return BrowseTree(tabs = tabs, byId = index)
        }
    }
}
