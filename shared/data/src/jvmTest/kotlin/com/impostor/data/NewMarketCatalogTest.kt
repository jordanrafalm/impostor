package com.impostor.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class NewMarketCatalogTest {
    @Test
    fun `new markets have stable unique ids and enough named entries`() {
        fun document(path: String) = Json.parseToJsonElement(
            assertNotNull(javaClass.getResource(path), path).readText(),
        ).jsonObject.getValue("markets").jsonObject

        val markets = document("/seed/market-prompts.json")
        val newMarkets = markets.filterKeys { it in setOf("fr", "de", "tr") }
        assertEquals(setOf("fr", "de", "tr"), newMarkets.keys)

        val categoryIds = mutableSetOf<String>()
        val promptIds = mutableSetOf<String>()
        for ((market, value) in newMarkets) {
            val categories = value.jsonArray.map { it.jsonObject }
            assertEquals(setOf("actors", "influencers"), categories.map {
                it.getValue("kind").jsonPrimitive.content
            }.toSet())
            for (category in categories) {
                val kind = category.getValue("kind").jsonPrimitive.content
                val categoryId = category.getValue("id").jsonPrimitive.content
                assertEquals("$kind-$market", categoryId)
                assertTrue(categoryIds.add(categoryId), categoryId)
                val prompts = category.getValue("prompts").jsonArray.map { it.jsonObject }
                assertTrue(prompts.size >= 25, categoryId)
                assertEquals(prompts.size, prompts.map {
                    it.getValue("text").jsonPrimitive.content.lowercase()
                }.toSet().size, categoryId)
                for (prompt in prompts) {
                    val id = prompt.getValue("id").jsonPrimitive.content
                    val text = prompt.getValue("text").jsonPrimitive.content
                    val hint = prompt.getValue("hint").jsonPrimitive.content
                    assertTrue(id.matches(Regex("$categoryId-[a-z0-9-]+")), id)
                    assertTrue(promptIds.add(id), id)
                    assertTrue(text.isNotBlank() && hint.isNotBlank(), id)
                    assertTrue(!hint.equals(text, ignoreCase = true), id)
                }
            }
        }
    }
}
