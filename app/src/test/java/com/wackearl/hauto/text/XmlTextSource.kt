package com.wackearl.hauto.text

import com.wackearl.hauto.R
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Reads the real string resources, so JVM tests run without a Context. */
class XmlTextSource(folder: String = "values") : TextSource {
    private val byName = readStrings(folder)
    private val names: Map<Int, String> =
        R.string::class.java.fields.associate { it.getInt(null) to it.name }

    override fun get(id: Int, vararg args: Any): String {
        val raw = byName.getValue(names.getValue(id))
        return if (args.isEmpty()) raw else String.format(raw, *args)
    }

    companion object {
        fun readStrings(folder: String): Map<String, String> {
            val document = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(File("src/main/res/$folder/strings.xml"))
            val nodes = document.getElementsByTagName("string")
            return (0 until nodes.length).associate { index ->
                val element = nodes.item(index) as Element
                element.getAttribute("name") to element.textContent.replace("\\'", "'")
            }
        }
    }
}
