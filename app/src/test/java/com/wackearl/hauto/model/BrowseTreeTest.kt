package com.wackearl.hauto.model

import com.wackearl.hauto.text.XmlTextSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseTreeTest {

    private val texts = XmlTextSource()

    @Test
    fun dummyTreeSatisfiesAndroidAutoRootConstraints() {
        val tree = DummyMenuFactory(texts).create()

        assertTrue("Root must have 1..4 tabs", tree.tabs.size in 1..BrowseTree.MAX_ROOT_TABS)
        assertEquals(3, tree.tabs.size)

        val rootChildren = tree.childrenOf(BrowseTree.ROOT_ID)
        assertNotNull(rootChildren)
        assertEquals(tree.tabs, rootChildren)
        assertTrue(
            "All root children must be browsable folders",
            rootChildren!!.all { it is MenuItem.Folder },
        )
    }

    @Test
    fun dummyTreeHasUniqueIdsAndNoToggleActions() {
        val tree = DummyMenuFactory(texts).create()
        val allItems = tree.allItems()
        val ids = allItems.map { it.id }

        assertEquals("All media IDs must be unique", ids.size, ids.toSet().size)

        val actionItems = allItems.filterIsInstance<MenuItem.ActionItem>()
        assertTrue(actionItems.isNotEmpty())
        assertTrue(
            "No action may use toggle",
            actionItems.none { it.actionId.lowercase().contains("toggle") },
        )
    }

    @Test
    fun garageTabHasSeparateOnAndOffEntriesWithoutGateOpener() {
        val tree = DummyMenuFactory(texts).create()
        val garageChildren = tree.childrenOf(DummyMenuFactory.TAB_GARAGE)
        assertNotNull(garageChildren)

        val actionIds = garageChildren!!.filterIsInstance<MenuItem.ActionItem>().map { it.actionId }
        assertEquals(
            listOf(
                DummyMenuFactory.ACTION_GARAGE_LIGHT_ON,
                DummyMenuFactory.ACTION_GARAGE_LIGHT_OFF,
                DummyMenuFactory.ACTION_PARK_ASSIST_ON,
                DummyMenuFactory.ACTION_PARK_ASSIST_OFF,
                DummyMenuFactory.ACTION_FLOODLIGHT_ON,
                DummyMenuFactory.ACTION_FLOODLIGHT_OFF,
            ),
            actionIds,
        )
        assertFalse(
            "Garage gate opener must not be included in v1",
            actionIds.any { it.contains("opener") || it.contains("gate") || it.contains("tor") },
        )
    }

    @Test
    fun statusTabHasFiveDummyStatusItems() {
        val tree = DummyMenuFactory(texts).create()
        val statusChildren = tree.childrenOf(DummyMenuFactory.TAB_STATUS)
        assertNotNull(statusChildren)

        val statusItems = statusChildren!!.filterIsInstance<MenuItem.StatusItem>()
        assertEquals(5, statusItems.size)
        assertTrue(statusItems.all { it.subtitle.isNotBlank() })
    }

    @Test
    fun testTabHasPlayableAndBrowseTriggerEntries() {
        val tree = DummyMenuFactory(texts).create()
        val folder = tree.findById(DummyMenuFactory.TEST_FOLDER_TRIGGER) as? MenuItem.Folder
        assertNotNull(folder)
        assertTrue(folder!!.triggerOnBrowse)
        assertEquals(1, folder.children.size)
        assertEquals(DummyMenuFactory.TEST_FOLDER_TRIGGER_INFO, folder.children.first().id)

        assertTrue(tree.findById(DummyMenuFactory.TEST_ACTION_PING) is MenuItem.ActionItem)
        assertTrue(tree.findById(DummyMenuFactory.TEST_ACTION_ERROR) is MenuItem.ActionItem)
        assertNull(tree.childrenOf("non_existent_parent"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun createRejectsMoreThanFourRootTabs() {
        val tabs = (1..5).map { idx ->
            MenuItem.Folder(
                id = "tab_$idx",
                title = "Tab $idx",
                icon = MenuIcon.TEST,
                children = emptyList(),
            )
        }
        BrowseTree.create(tabs)
    }

    @Test(expected = IllegalArgumentException::class)
    fun createRejectsEmptyTabs() {
        BrowseTree.create(emptyList())
    }

    @Test(expected = IllegalArgumentException::class)
    fun createRejectsDuplicateIds() {
        val tab = MenuItem.Folder(
            id = "tab_dup",
            title = "Dup",
            icon = MenuIcon.TEST,
            children = listOf(
                MenuItem.StatusItem(id = "same_id", title = "A", subtitle = "1", icon = MenuIcon.SENSOR),
                MenuItem.StatusItem(id = "same_id", title = "B", subtitle = "2", icon = MenuIcon.SENSOR),
            ),
        )
        BrowseTree.create(listOf(tab))
    }

    @Test(expected = IllegalArgumentException::class)
    fun createRejectsToggleActionId() {
        val tab = MenuItem.Folder(
            id = "tab_bad",
            title = "Bad",
            icon = MenuIcon.TEST,
            children = listOf(
                MenuItem.ActionItem(
                    id = "a1",
                    title = "Toggle Light",
                    icon = MenuIcon.POWER_ON,
                    actionId = "light.toggle",
                ),
            ),
        )
        BrowseTree.create(listOf(tab))
    }

    @Test(expected = IllegalArgumentException::class)
    fun createRejectsDepthGreaterThanThree() {
        val level4 = MenuItem.StatusItem(id = "l4", title = "L4", subtitle = "s", icon = MenuIcon.SENSOR)
        val level3 = MenuItem.Folder(id = "l3", title = "L3", icon = MenuIcon.TEST, children = listOf(level4))
        val level2 = MenuItem.Folder(id = "l2", title = "L2", icon = MenuIcon.TEST, children = listOf(level3))
        val level1 = MenuItem.Folder(id = "l1", title = "L1", icon = MenuIcon.TEST, children = listOf(level2))
        BrowseTree.create(listOf(level1))
    }
}
