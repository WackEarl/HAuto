package com.wackearl.hauto.text

import org.junit.Assert.assertEquals
import org.junit.Test

class StringResourcesTest {

    private val english = XmlTextSource.readStrings("values")
    private val german = XmlTextSource.readStrings("values-de")

    @Test
    fun englishAndGermanDefineTheSameKeys() {
        assertEquals(english.keys, german.keys)
    }

    @Test
    fun englishAndGermanUseTheSamePlaceholders() {
        val placeholder = Regex("%\\d\\$[sd]")
        for ((name, text) in english) {
            assertEquals(
                name,
                placeholder.findAll(text).map { it.value }.sorted().toList(),
                placeholder.findAll(german.getValue(name)).map { it.value }.sorted().toList(),
            )
        }
    }
}
