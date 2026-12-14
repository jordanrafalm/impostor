package com.impostor.data

import com.impostor.domain.CatalogRepository
import com.impostor.domain.Category
import com.impostor.domain.Prompt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
private data class SeedDocument(
    val schemaVersion: Int,
    val activeCategoryIds: List<String>,
    val categories: List<SeedCategory>,
)

@Serializable
private data class SeedCategory(
    val id: String,
    val name: String,
    val iconKey: String,
    val prompts: List<JsonElement>,
)

@Serializable
private data class MarketSeedDocument(
    val markets: Map<String, List<MarketSeedCategory>>,
)

@Serializable
private data class MarketSeedCategory(
    val id: String,
    val kind: String,
    val iconKey: String,
    val prompts: List<MarketSeedPrompt>,
)

@Serializable
private data class MarketSeedPrompt(
    val id: String,
    val text: String,
    val hint: String,
)

class SeedCatalogRepository(
    seedJson: String,
    marketJson: String? = null,
    locale: AppLocale = AppLocale.POLISH,
) : CatalogRepository {
    private val market = marketForAppLocale(locale)
    private val rawSeed = seedJsonFormat.decodeFromString<SeedDocument>(seedJson)
    private val seed = rawSeed.withMarket(
        marketJson = marketJson,
        market = this.market,
    )
    private val activeCategories = seed.activeCategoryIds.mapNotNull { id ->
        seed.categories.firstOrNull { it.id == id }
    }
    private val activeCategoryIds = activeCategories.mapTo(mutableSetOf()) { it.id }
    private val legacySessionCategories = if (marketJson != null) {
        seed.categories.filter { category ->
            category.id in LEGACY_CELEBRITY_CATEGORY_IDS ||
                (isMarketCelebrityCategory(category.id) && category.id !in activeCategoryIds)
        }
    } else {
        emptyList()
    }
    private val promptHints = buildPromptHints(activeCategories + legacySessionCategories)

    override fun categories(): List<Category> = activeCategories.map {
        Category(it.id, it.name, it.iconKey)
    }

    internal fun legacySessionCategories(): List<Category> = legacySessionCategories.map {
        Category(it.id, it.name, it.iconKey)
    }

    private fun SeedDocument.withMarket(
        marketJson: String?,
        market: AppMarket?,
    ): SeedDocument {
        if (marketJson == null || market == null) return this
        val replacementIds = mapOf(
            "polish_actors" to "actors-${market.code}",
            "polish_influencers" to "influencers-${market.code}",
        )
        val marketDocument = seedJsonFormat.decodeFromString<MarketSeedDocument>(marketJson)
        val allMarketCategories = marketDocument.markets.flatMap { (code, categories) ->
            val contentMarket = AppMarket.fromCode(code)
                ?: error("Unknown bundled prompt market: $code")
            categories.map { category -> category.toSeedCategory(contentMarket) }
        }
        require(marketDocument.markets.keys.containsAll(AppMarket.entries.map { it.code })) {
            "Bundled catalog is missing one or more session-compatible markets"
        }
        val polishMarketCategories = marketDocument.markets.getValue(AppMarket.POLAND.code)
        val legacyCategories = polishMarketCategories.map { it.toLegacyPolishCategory() }
        val activeIds = activeCategoryIds.map { replacementIds[it] ?: it }
        val baseCategories = categories.filterNot { it.id in LEGACY_CELEBRITY_CATEGORY_IDS }
        val categoriesById = (allMarketCategories + legacyCategories)
            .associateBy { it.id }
        return copy(
            activeCategoryIds = activeIds,
            categories = baseCategories + categoriesById.values,
        )
    }

    private fun MarketSeedCategory.toSeedCategory(contentMarket: AppMarket): SeedCategory {
        val name = when (kind) {
            "actors" -> actorCategoryName(contentMarket.locale)
            "influencers" -> influencerCategoryName(contentMarket.locale)
            else -> error("Unknown market category kind: $kind")
        }
        return SeedCategory(
            id = id,
            name = "$name · ${contentMarket.displayName}",
            iconKey = iconKey,
            prompts = prompts.map { prompt ->
                JsonObject(
                    mapOf(
                        "id" to JsonPrimitive(prompt.id),
                        "text" to JsonPrimitive(prompt.text),
                        "hint" to JsonPrimitive(prompt.hint),
                    ),
                )
            },
        )
    }

    private fun MarketSeedCategory.toLegacyPolishCategory(): SeedCategory {
        val legacyId = when (kind) {
            "actors" -> "polish_actors"
            "influencers" -> "polish_influencers"
            else -> error("Unknown market category kind: $kind")
        }
        val name = when (kind) {
            "actors" -> actorCategoryName(AppLocale.POLISH)
            "influencers" -> influencerCategoryName(AppLocale.POLISH)
            else -> error("Unknown market category kind: $kind")
        }
        return SeedCategory(
            id = legacyId,
            name = "$name · ${AppMarket.POLAND.displayName}",
            iconKey = iconKey,
            prompts = prompts.mapIndexed { index, prompt ->
                JsonObject(
                    mapOf(
                        "id" to JsonPrimitive("$legacyId-${(index + 1).toString().padStart(3, '0')}"),
                        "text" to JsonPrimitive(prompt.text),
                        "hint" to JsonPrimitive(prompt.hint),
                    ),
                )
            },
        )
    }

    override fun prompts(categoryIds: Set<String>): List<Prompt> =
        (activeCategories + legacySessionCategories.filter { it.id in categoryIds })
        .filter { it.id in categoryIds }
        .flatMap { category ->
            category.prompts.mapIndexed { index, prompt ->
                val (id, text) = prompt.toSeedPrompt(category.id, index)
                Prompt(id, category.id, text, prompt.hint(text, promptHints))
            }
        }
}

private val LEGACY_CELEBRITY_CATEGORY_IDS = setOf("polish_actors", "polish_influencers")

private fun isMarketCelebrityCategory(categoryId: String): Boolean =
    AppMarket.entries.any { market ->
        categoryId == "actors-${market.code}" || categoryId == "influencers-${market.code}"
    }

private fun JsonElement.toSeedPrompt(categoryId: String, index: Int): Pair<String, String> =
    when (this) {
        is JsonPrimitive -> "$categoryId-${(index + 1).toString().padStart(3, '0')}" to jsonPrimitive.content
        else -> (jsonObject["id"]?.jsonPrimitive?.content
            ?: "$categoryId-${(index + 1).toString().padStart(3, '0')}") to
            jsonObject["text"]!!.jsonPrimitive.content
    }

private fun JsonElement.hint(text: String, promptHints: Map<String, String>): String =
    if (this is JsonPrimitive) {
        promptHints[text] ?: error("Missing semantic hint for seed prompt: $text")
    } else {
        jsonObject["hint"]?.jsonPrimitive?.content
            ?.takeIf { it.isNotBlank() }
            ?: promptHints[text]
            ?: error("Missing semantic hint for seed prompt: $text")
    }

private val curatedPromptHints = mapOf(
    "Pingwin" to "Antarktyda",
    "Foka" to "Wąsy",
    "Renifer" to "Sanie",
    "Lis polarny" to "Biel",
    "Sowa śnieżna" to "Noc",
    "Niedźwiedź polarny" to "Lód",
    "Drzewo" to "Liść",
    "Las" to "Ścieżka",
    "Plaża" to "Parasol",
    "Lotnisko" to "Walizka",
    "Biblioteka" to "Czytelnia",
    "Muzeum" to "Eksponat",
)

private fun buildPromptHints(categories: List<SeedCategory>): Map<String, String> = buildMap {
    categories.forEach { category ->
        val texts = category.prompts.mapIndexed { index, prompt ->
            prompt.toSeedPrompt(category.id, index).second
        }
        texts.forEachIndexed { index, text ->
            put(text, texts[(index + 1) % texts.size])
        }
    }
    putAll(curatedPromptHints)
}

private val seedJsonFormat = Json { ignoreUnknownKeys = true }

expect fun bundledCatalogRepository(locale: AppLocale = currentAppLocale()): CatalogRepository

internal fun localizedCatalogRepository(
    locale: AppLocale,
    readCatalog: (String) -> String?,
): CatalogRepository {
    val localizedCatalog = readCatalog(locale.catalogFileName)
        ?.let(::parseCatalog)
    if (localizedCatalog != null) return localizedCatalog

    if (locale == AppLocale.POLISH) {
        error("Bundled Polish catalog is missing or invalid")
    }

    return readCatalog(AppLocale.POLISH.catalogFileName)
        ?.let(::parseCatalog)
        ?: error("Bundled Polish fallback catalog is missing or invalid")
}

internal fun localizedCatalogRepository(
    locale: AppLocale,
    market: AppMarket,
    readCatalog: (String) -> String?,
): CatalogRepository {
    val marketJson = readCatalog(market.catalogFileName)
        ?: error("Bundled prompt market is missing: ${market.code}")
    return readCatalog(locale.catalogFileName)
        ?.let { parseCatalog(it, marketJson, locale) }
        ?: error("Bundled ${locale.languageTag} catalog is missing or invalid")
}

private fun parseCatalog(
    json: String,
    marketJson: String? = null,
    locale: AppLocale = AppLocale.POLISH,
): CatalogRepository? = runCatching {
    val repository = SeedCatalogRepository(json, marketJson, locale)
    val categoryIds = repository.categories().mapTo(mutableSetOf()) { it.id }
    val prompts = repository.prompts(categoryIds)
    require(prompts.all { it.text.isNotBlank() && it.hint.isNotBlank() })
    require(prompts.size == prompts.map { it.id }.toSet().size)
    repository
}.getOrNull()
