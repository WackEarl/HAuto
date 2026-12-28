package com.wackearl.hauto.model

import com.wackearl.hauto.R
import com.wackearl.hauto.text.TextSource
class DummyMenuFactory(private val texts: TextSource) {
    fun createTestTab(): MenuItem.Folder = MenuItem.Folder(
        id = TAB_TEST,
        title = texts.get(R.string.demo_tab_test),
        icon = MenuIcon.TEST,
        contentStyle = ContentStyle.LIST,
        children = listOf(
            MenuItem.ActionItem(
                id = TEST_ACTION_PING,
                title = texts.get(R.string.demo_ping_title),
                subtitle = texts.get(R.string.demo_ping_subtitle),
                icon = MenuIcon.ACTION,
                groupTitle = texts.get(R.string.demo_group_playback),
                actionId = TEST_ACTION_PING,
            ),
            MenuItem.ActionItem(
                id = TEST_ACTION_ERROR,
                title = texts.get(R.string.demo_error_title),
                subtitle = texts.get(R.string.demo_error_subtitle),
                icon = MenuIcon.ACTION,
                groupTitle = texts.get(R.string.demo_group_playback),
                actionId = TEST_ACTION_ERROR,
            ),
            MenuItem.Folder(
                id = TEST_FOLDER_TRIGGER,
                title = texts.get(R.string.demo_folder_title),
                subtitle = texts.get(R.string.demo_not_triggered),
                icon = MenuIcon.FOLDER_TRIGGER,
                groupTitle = texts.get(R.string.demo_group_list),
                triggerOnBrowse = true,
                contentStyle = ContentStyle.LIST,
                children = listOf(
                    MenuItem.StatusItem(
                        id = TEST_FOLDER_TRIGGER_INFO,
                        title = texts.get(R.string.demo_counter_title),
                        subtitle = texts.get(R.string.demo_not_triggered),
                        icon = MenuIcon.SENSOR,
                    ),
                ),
            ),
        ),
    )

    fun create(): BrowseTree {
        val garageTab = MenuItem.Folder(
            id = TAB_GARAGE,
            title = texts.get(R.string.demo_tab_garage),
            icon = MenuIcon.GARAGE,
            contentStyle = ContentStyle.LIST,
            children = listOf(
                MenuItem.ActionItem(
                    id = ACTION_GARAGE_LIGHT_ON,
                    title = texts.get(R.string.entry_title_on, texts.get(R.string.demo_garage_light)),
                    subtitle = texts.get(R.string.demo_switch_on),
                    icon = MenuIcon.POWER_ON,
                    groupTitle = texts.get(R.string.demo_garage_light),
                    actionId = ACTION_GARAGE_LIGHT_ON,
                ),
                MenuItem.ActionItem(
                    id = ACTION_GARAGE_LIGHT_OFF,
                    title = texts.get(R.string.entry_title_off, texts.get(R.string.demo_garage_light)),
                    subtitle = texts.get(R.string.demo_switch_off),
                    icon = MenuIcon.POWER_OFF,
                    groupTitle = texts.get(R.string.demo_garage_light),
                    actionId = ACTION_GARAGE_LIGHT_OFF,
                ),
                MenuItem.ActionItem(
                    id = ACTION_PARK_ASSIST_ON,
                    title = texts.get(R.string.entry_title_on, texts.get(R.string.demo_park_assist)),
                    subtitle = texts.get(R.string.demo_switch_on),
                    icon = MenuIcon.POWER_ON,
                    groupTitle = texts.get(R.string.demo_park_assist),
                    actionId = ACTION_PARK_ASSIST_ON,
                ),
                MenuItem.ActionItem(
                    id = ACTION_PARK_ASSIST_OFF,
                    title = texts.get(R.string.entry_title_off, texts.get(R.string.demo_park_assist)),
                    subtitle = texts.get(R.string.demo_switch_off),
                    icon = MenuIcon.POWER_OFF,
                    groupTitle = texts.get(R.string.demo_park_assist),
                    actionId = ACTION_PARK_ASSIST_OFF,
                ),
                MenuItem.ActionItem(
                    id = ACTION_FLOODLIGHT_ON,
                    title = texts.get(R.string.entry_title_on, texts.get(R.string.demo_floodlight)),
                    subtitle = texts.get(R.string.demo_switch_on),
                    icon = MenuIcon.POWER_ON,
                    groupTitle = texts.get(R.string.demo_floodlight),
                    actionId = ACTION_FLOODLIGHT_ON,
                ),
                MenuItem.ActionItem(
                    id = ACTION_FLOODLIGHT_OFF,
                    title = texts.get(R.string.entry_title_off, texts.get(R.string.demo_floodlight)),
                    subtitle = texts.get(R.string.demo_switch_off),
                    icon = MenuIcon.POWER_OFF,
                    groupTitle = texts.get(R.string.demo_floodlight),
                    actionId = ACTION_FLOODLIGHT_OFF,
                ),
            ),
        )

        val statusTab = MenuItem.Folder(
            id = TAB_STATUS,
            title = texts.get(R.string.demo_tab_status),
            icon = MenuIcon.STATUS,
            contentStyle = ContentStyle.LIST,
            children = listOf(
                MenuItem.StatusItem(
                    id = STATUS_GARAGE_GATE,
                    title = texts.get(R.string.demo_gate),
                    subtitle = texts.get(R.string.demo_closed),
                    icon = MenuIcon.SENSOR,
                ),
                MenuItem.StatusItem(
                    id = STATUS_GARAGE_DOOR,
                    title = texts.get(R.string.demo_door),
                    subtitle = texts.get(R.string.demo_closed),
                    icon = MenuIcon.SENSOR,
                ),
                MenuItem.StatusItem(
                    id = STATUS_PARK_DISTANCE,
                    title = texts.get(R.string.demo_distance),
                    subtitle = texts.get(R.string.demo_distance_value),
                    icon = MenuIcon.SENSOR,
                ),
                MenuItem.StatusItem(
                    id = STATUS_GARAGE_MOTION,
                    title = texts.get(R.string.demo_motion),
                    subtitle = texts.get(R.string.demo_no_motion),
                    icon = MenuIcon.SENSOR,
                ),
                MenuItem.StatusItem(
                    id = STATUS_DOORBELL,
                    title = texts.get(R.string.demo_doorbell),
                    subtitle = texts.get(R.string.demo_inactive),
                    icon = MenuIcon.SENSOR,
                ),
            ),
        )

        return BrowseTree.create(listOf(garageTab, statusTab, createTestTab()))
    }

    companion object {
        const val TAB_GARAGE = "tab_garage"
        const val TAB_STATUS = "tab_status"
        const val TAB_TEST = "tab_test"

        const val ACTION_GARAGE_LIGHT_ON = "garage_light_on"
        const val ACTION_GARAGE_LIGHT_OFF = "garage_light_off"
        const val ACTION_PARK_ASSIST_ON = "garage_park_assist_on"
        const val ACTION_PARK_ASSIST_OFF = "garage_park_assist_off"
        const val ACTION_FLOODLIGHT_ON = "garage_floodlight_on"
        const val ACTION_FLOODLIGHT_OFF = "garage_floodlight_off"

        const val STATUS_GARAGE_GATE = "status_garage_gate"
        const val STATUS_GARAGE_DOOR = "status_garage_door"
        const val STATUS_PARK_DISTANCE = "status_park_distance"
        const val STATUS_GARAGE_MOTION = "status_garage_motion"
        const val STATUS_DOORBELL = "status_doorbell"

        const val TEST_ACTION_PING = "test_action_ping"
        const val TEST_ACTION_ERROR = "test_action_error"
        const val TEST_FOLDER_TRIGGER = "test_folder_trigger"
        const val TEST_FOLDER_TRIGGER_INFO = "test_folder_trigger_info"
    }
}
