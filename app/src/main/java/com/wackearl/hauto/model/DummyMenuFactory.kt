package com.wackearl.hauto.model

object DummyMenuFactory {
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

    fun create(): BrowseTree {
        val garageTab = MenuItem.Folder(
            id = TAB_GARAGE,
            title = "Garage",
            icon = MenuIcon.GARAGE,
            contentStyle = ContentStyle.LIST,
            children = listOf(
                MenuItem.ActionItem(
                    id = ACTION_GARAGE_LIGHT_ON,
                    title = "Garagenlicht an",
                    subtitle = "Dummy-Schalter (einschalten)",
                    icon = MenuIcon.POWER_ON,
                    groupTitle = "Garagenlicht",
                    actionId = ACTION_GARAGE_LIGHT_ON,
                ),
                MenuItem.ActionItem(
                    id = ACTION_GARAGE_LIGHT_OFF,
                    title = "Garagenlicht aus",
                    subtitle = "Dummy-Schalter (ausschalten)",
                    icon = MenuIcon.POWER_OFF,
                    groupTitle = "Garagenlicht",
                    actionId = ACTION_GARAGE_LIGHT_OFF,
                ),
                MenuItem.ActionItem(
                    id = ACTION_PARK_ASSIST_ON,
                    title = "Parkhilfe an",
                    subtitle = "Dummy-Schalter (einschalten)",
                    icon = MenuIcon.POWER_ON,
                    groupTitle = "Parkhilfe",
                    actionId = ACTION_PARK_ASSIST_ON,
                ),
                MenuItem.ActionItem(
                    id = ACTION_PARK_ASSIST_OFF,
                    title = "Parkhilfe aus",
                    subtitle = "Dummy-Schalter (ausschalten)",
                    icon = MenuIcon.POWER_OFF,
                    groupTitle = "Parkhilfe",
                    actionId = ACTION_PARK_ASSIST_OFF,
                ),
                MenuItem.ActionItem(
                    id = ACTION_FLOODLIGHT_ON,
                    title = "Flutlicht an",
                    subtitle = "Dummy-Schalter (einschalten)",
                    icon = MenuIcon.POWER_ON,
                    groupTitle = "Flutlicht",
                    actionId = ACTION_FLOODLIGHT_ON,
                ),
                MenuItem.ActionItem(
                    id = ACTION_FLOODLIGHT_OFF,
                    title = "Flutlicht aus",
                    subtitle = "Dummy-Schalter (ausschalten)",
                    icon = MenuIcon.POWER_OFF,
                    groupTitle = "Flutlicht",
                    actionId = ACTION_FLOODLIGHT_OFF,
                ),
            ),
        )

        val statusTab = MenuItem.Folder(
            id = TAB_STATUS,
            title = "Status",
            icon = MenuIcon.STATUS,
            contentStyle = ContentStyle.LIST,
            children = listOf(
                MenuItem.StatusItem(
                    id = STATUS_GARAGE_GATE,
                    title = "Garagentor",
                    subtitle = "geschlossen (Dummy)",
                    icon = MenuIcon.SENSOR,
                ),
                MenuItem.StatusItem(
                    id = STATUS_GARAGE_DOOR,
                    title = "Garagentür",
                    subtitle = "geschlossen (Dummy)",
                    icon = MenuIcon.SENSOR,
                ),
                MenuItem.StatusItem(
                    id = STATUS_PARK_DISTANCE,
                    title = "Parkabstand",
                    subtitle = "120 cm (Dummy)",
                    icon = MenuIcon.SENSOR,
                ),
                MenuItem.StatusItem(
                    id = STATUS_GARAGE_MOTION,
                    title = "Bewegung Garage",
                    subtitle = "keine Bewegung (Dummy)",
                    icon = MenuIcon.SENSOR,
                ),
                MenuItem.StatusItem(
                    id = STATUS_DOORBELL,
                    title = "Klingel",
                    subtitle = "inaktiv (Dummy)",
                    icon = MenuIcon.SENSOR,
                ),
            ),
        )

        val testTab = MenuItem.Folder(
            id = TAB_TEST,
            title = "Test",
            icon = MenuIcon.TEST,
            contentStyle = ContentStyle.LIST,
            children = listOf(
                MenuItem.ActionItem(
                    id = TEST_ACTION_PING,
                    title = "Dummy-Aktion testen",
                    subtitle = "Tippen zeigt Zeitstempel in Wiedergabe",
                    icon = MenuIcon.ACTION,
                    groupTitle = "Wiedergabe-Auslöser",
                    actionId = TEST_ACTION_PING,
                ),
                MenuItem.ActionItem(
                    id = TEST_ACTION_ERROR,
                    title = "Fehleranzeige testen",
                    subtitle = "Simuliert STATE_ERROR mit Fehlertext",
                    icon = MenuIcon.ACTION,
                    groupTitle = "Wiedergabe-Auslöser",
                    actionId = TEST_ACTION_ERROR,
                ),
                MenuItem.Folder(
                    id = TEST_FOLDER_TRIGGER,
                    title = "Ordner-Auslöser (Test)",
                    subtitle = "Noch nicht ausgelöst",
                    icon = MenuIcon.FOLDER_TRIGGER,
                    groupTitle = "Listen-Auslöser (onLoadChildren)",
                    triggerOnBrowse = true,
                    contentStyle = ContentStyle.LIST,
                    children = listOf(
                        MenuItem.StatusItem(
                            id = TEST_FOLDER_TRIGGER_INFO,
                            title = "onLoadChildren-Zähler",
                            subtitle = "Noch nicht ausgelöst",
                            icon = MenuIcon.SENSOR,
                        ),
                    ),
                ),
            ),
        )

        return BrowseTree.create(listOf(garageTab, statusTab, testTab))
    }
}
