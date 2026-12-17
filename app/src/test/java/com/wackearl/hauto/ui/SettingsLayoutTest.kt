package com.wackearl.hauto.ui

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Guards the settings and picker layouts against regressions that made the
 * settings screen unusable on Android 15/16 phones: content drawn under the
 * platform action bar, and URL placeholders that looked like saved values.
 */
class SettingsLayoutTest {

    private val androidNs = "http://schemas.android.com/apk/res/android"

    private fun res(path: String): File {
        val candidates = listOf(File("src/main/res/$path"), File("app/src/main/res/$path"))
        return candidates.firstOrNull { it.isFile }
            ?: error("Resource not found: $path")
    }

    private fun elements(path: String): List<Element> {
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder().parse(res(path))
        val nodes = doc.getElementsByTagName("*")
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private fun Element.android(name: String): String? =
        getAttributeNS(androidNs, name).takeIf { it.isNotEmpty() }

    private fun Element.id(): String? = android("id")?.substringAfter("/")

    private fun input(path: String, id: String): Element =
        elements(path).first { it.id() == id }

    @Test
    fun themesDoNotUsePlatformActionBar() {
        for (styles in listOf("values/styles.xml", "values-v29/styles.xml")) {
            val theme = elements(styles).first { it.tagName == "style" && it.getAttribute("name") == "Theme.HAuto" }
            assertTrue(
                "$styles: Theme.HAuto must be a NoActionBar theme, was " + theme.getAttribute("parent"),
                theme.getAttribute("parent").endsWith(".NoActionBar"),
            )
        }
    }

    @Test
    fun settingsAndPickerLayoutsHaveAppBarAboveContent() {
        for ((layout, contentId) in listOf(
            "layout/activity_settings.xml" to "settings_scroll",
            "layout/activity_entity_picker.xml" to "picker_content",
        )) {
            val all = elements(layout)
            assertEquals("$layout root", "LinearLayout", all.first().tagName)
            assertTrue("$layout needs an app bar", all.any { it.id() == "app_bar" && it.tagName == "Toolbar" })
            assertTrue("$layout needs content container $contentId", all.any { it.id() == contentId })
        }
    }

    @Test
    fun urlFieldsUseHintsOnlyAndNeverPrefillExampleUrls() {
        val layout = "layout/activity_settings.xml"
        val expectedHints = mapOf(
            "input_primary_url" to "@string/settings_primary_url_hint",
            "input_fallback_url" to "@string/settings_fallback_url_hint",
        )
        for ((id, hint) in expectedHints) {
            val field = input(layout, id)
            assertEquals("$id hint", hint, field.android("hint"))
            assertFalse("$id must not set android:text", field.hasAttributeNS(androidNs, "text"))
            assertEquals("$id hint color", "@color/input_hint", field.android("textColorHint"))
        }
    }

    @Test
    fun tokenFieldUsesNormalFontAndDimHint() {
        val field = input("layout/activity_settings.xml", "input_token")
        assertEquals("sans-serif", field.android("fontFamily"))
        assertEquals("@color/input_hint", field.android("textColorHint"))
        assertFalse(field.hasAttributeNS(androidNs, "text"))
    }

    @Test
    fun everySettingsInputHasALabelAboveIt() {
        val all = elements("layout/activity_settings.xml")
        val labels = all.filter { it.tagName == "TextView" }.mapNotNull { it.android("text") }
        assertTrue(labels.contains("@string/settings_primary_url_label"))
        assertTrue(labels.contains("@string/settings_fallback_url_label"))
        assertTrue(labels.contains("@string/settings_token_label"))
        val order = all.mapNotNull { it.id() ?: it.android("text") }
        assertTrue(order.indexOf("@string/settings_primary_url_label") < order.indexOf("input_primary_url"))
        assertTrue(order.indexOf("@string/settings_fallback_url_label") < order.indexOf("input_fallback_url"))
        assertTrue(order.indexOf("@string/settings_token_label") < order.indexOf("input_token"))
    }
}
