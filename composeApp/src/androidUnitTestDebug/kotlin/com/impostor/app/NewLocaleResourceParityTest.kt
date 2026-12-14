package com.impostor.app

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class NewLocaleResourceParityTest {
    @Test
    fun `new locale resources keep every key and format argument`() {
        val roots = listOf(
            File("src/commonMain/composeResources"),
            File("composeApp/src/commonMain/composeResources"),
        )
        val root = assertNotNull(roots.firstOrNull { it.isDirectory })
        val source = File(root, "values")
        val tokens = Regex("%\\d+\\$[sd]|%%")
        for (locale in listOf("fr", "de", "tr")) {
            for (file in source.listFiles().orEmpty().filter { it.extension == "xml" }) {
                val original = strings(file)
                val localized = strings(File(root, "values-$locale/${file.name}"))
                assertEquals(original.keys, localized.keys, "$locale ${file.name}")
                original.forEach { (key, value) ->
                    val translated = localized.getValue(key)
                    assertTrue(translated.isNotBlank(), "$locale $key is blank")
                    assertEquals(
                        tokens.findAll(value).map { it.value }.sorted().toList(),
                        tokens.findAll(translated).map { it.value }.sorted().toList(),
                        "$locale $key format arguments",
                    )
                }
            }
        }
    }

    private fun strings(file: File): Map<String, String> {
        assertTrue(file.isFile, "Missing ${file.path}")
        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val nodes = factory.newDocumentBuilder().parse(file).getElementsByTagName("string")
        return (0 until nodes.length).associate { index ->
            val node = nodes.item(index)
            node.attributes.getNamedItem("name").nodeValue to node.textContent
        }
    }
}
