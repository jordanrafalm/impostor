package com.impostor.data

import com.impostor.domain.CatalogRepository
import com.impostor.domain.Category
import com.impostor.domain.Prompt
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Unvalidated prompt record as published remotely. */
data class RemotePrompt(
    val id: String,
    val categoryId: String?,
    val text: String?,
    val hint: String?,
    val active: Boolean,
    val locale: String? = null,
    val market: String? = null,
)

interface RemotePromptSource {
    /** Returns all remote prompt records; throws on any fetch failure. */
    suspend fun fetchPrompts(): List<RemotePrompt>
}

interface PromptSnapshotStore {
    fun read(): String?
    fun write(snapshot: String)
}

@Serializable
private data class PromptSnapshot(
    val schemaVersion: Int = SNAPSHOT_VERSION,
    val prompts: List<SnapshotPrompt>,
)

@Serializable
private data class SnapshotPrompt(
    val id: String,
    val categoryId: String,
    val text: String,
    val hint: String,
    val locale: String = AppLocale.POLISH.languageTag,
    val market: String? = null,
)

private const val SNAPSHOT_VERSION = 3
private val SUPPORTED_SNAPSHOT_VERSIONS = setOf(1, 2, SNAPSHOT_VERSION)
private const val MAX_FIELD_LENGTH = 200
private val snapshotJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/**
 * Bundled catalog plus additive remote prompts. Reads always see an immutable snapshot, so a
 * refresh never alters a list already handed out (e.g. to a game in progress).
 */
class SyncedCatalogRepository(
    private val bundled: CatalogRepository,
    private val source: RemotePromptSource,
    private val store: PromptSnapshotStore,
    private val locale: AppLocale = currentAppLocale(),
) : CatalogRepository {
    private val market = marketForAppLocale(locale)
    private val categories = bundled.categories()
    private val categoryIds = categories.map { it.id }.toSet()
    private val compatibilityCategories = (bundled as? SeedCatalogRepository)
        ?.legacySessionCategories()
        .orEmpty()
    private val compatibilityCategoryIds = compatibilityCategories.map { it.id }.toSet()
    private val promptCategoryIds = categoryIds + compatibilityCategoryIds
    private val knownCategoryIds = promptCategoryIds + AppMarket.entries.flatMap { market ->
        listOf("actors-${market.code}", "influencers-${market.code}")
    }
    private val bundledPrompts = bundled.prompts(promptCategoryIds)
    private val bundledPromptIds = bundledPrompts.mapTo(mutableSetOf()) { it.id }

    private var snapshotNeedsUpgrade = false

    @Volatile
    private var cachedRemotePrompts: List<RemotePrompt> = loadCachedPrompts()

    override fun categories(): List<Category> = categories

    /** Hidden legacy categories remain readable only for restored sessions, not new setup. */
    fun compatibilityCategories(): List<Category> = compatibilityCategories

    override fun prompts(categoryIds: Set<String>): List<Prompt> =
        mergePrompts(bundledPrompts, promptsForCategories(cachedRemotePrompts, categoryIds))
            .filter { it.categoryId in categoryIds }

    /** Refreshes asynchronously for callers; failures retain the previous valid snapshot. */
    suspend fun refresh(): Result<Unit> {
        val records = try {
            source.fetchPrompts()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            return Result.failure(exception)
        }
        val valid = withLegacyPolishCategoryCopies(validateRemotePrompts(records, knownCategoryIds))
        val merged = mergeRemotePrompts(cachedRemotePrompts, valid)
            .filterNot { normalizedRemoteLocale(it.locale) == locale.languageTag && it.id in bundledPromptIds }
        if (merged == cachedRemotePrompts && !snapshotNeedsUpgrade) return Result.success(Unit)
        try {
            store.write(snapshotJson.encodeToString(PromptSnapshot(prompts = merged.map {
                SnapshotPrompt(
                    it.id,
                    it.categoryId.orEmpty(),
                    it.text.orEmpty(),
                    it.hint.orEmpty(),
                    it.locale ?: AppLocale.POLISH.languageTag,
                    it.market,
                )
            })))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            return Result.failure(exception)
        }
        // Keep the in-memory view consistent with what a restart would load only when persisted.
        cachedRemotePrompts = merged
        snapshotNeedsUpgrade = false
        return Result.success(Unit)
    }

    private fun loadCachedPrompts(): List<RemotePrompt> = try {
        store.read()?.let { raw ->
            val snapshot = snapshotJson.decodeFromString<PromptSnapshot>(raw)
            if (snapshot.schemaVersion !in SUPPORTED_SNAPSHOT_VERSIONS) {
                return emptyList()
            }
            snapshotNeedsUpgrade = snapshot.schemaVersion != SNAPSHOT_VERSION
            withLegacyPolishCategoryCopies(validateRemotePrompts(snapshot.prompts.map {
                RemotePrompt(
                    it.id,
                    it.categoryId,
                    it.text,
                    it.hint,
                    active = true,
                    locale = it.locale,
                    market = it.market,
                )
            }, knownCategoryIds))
        }.orEmpty()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        emptyList()
    }

    private fun promptsForCategories(
        records: List<RemotePrompt>,
        requestedCategoryIds: Set<String>,
    ): List<Prompt> {
        val matching = validateRemotePrompts(records, knownCategoryIds).filter { record ->
            val categoryId = record.categoryId.orEmpty()
            val categoryMarket = marketCodeForCategory(categoryId)
            val categoryLocale = categoryMarket
                ?.let { AppMarket.fromCode(it) }
                ?.locale
                ?.languageTag
                ?: locale.languageTag
            normalizedRemoteLocale(record.locale) == categoryLocale &&
                categoryId in requestedCategoryIds &&
                if (categoryMarket != null) {
                    record.market == categoryMarket
                } else {
                    record.market == null || record.market == market.code
                }
        }
        return matching.groupBy { it.categoryId.orEmpty() to it.id }.values.map { sameId ->
            val categoryMarket = marketCodeForCategory(sameId.first().categoryId.orEmpty())
            sameId.firstOrNull { it.market == (categoryMarket ?: market.code) }
                ?: sameId.firstOrNull { it.market == market.code }
                ?: sameId.first { it.market == null }
        }.map { Prompt(it.id, it.categoryId.orEmpty(), it.text.orEmpty(), it.hint.orEmpty()) }
    }
}

private fun marketCodeForCategory(categoryId: String): String? {
    val oldPolishCategory = when (categoryId) {
        "polish_actors" -> "pl"
        "polish_influencers" -> "pl"
        else -> null
    }
    if (oldPolishCategory != null) return oldPolishCategory
    return AppMarket.entries.firstNotNullOfOrNull { market ->
        if (categoryId == "actors-${market.code}" || categoryId == "influencers-${market.code}") {
            market.code
        } else {
            null
        }
    }
}

private fun withLegacyPolishCategoryCopies(records: List<RemotePrompt>): List<RemotePrompt> =
    mergeRemotePrompts(emptyList(), buildList {
        records.forEach { record ->
            add(record)
            val legacyCategory = record.categoryId.orEmpty()
            val targetCategory = when (legacyCategory) {
                "polish_actors" -> "actors-pl"
                "polish_influencers" -> "influencers-pl"
                else -> null
            } ?: return@forEach
            if (record.market != null && record.market != AppMarket.POLAND.code) return@forEach
            val prefix = "$targetCategory-legacy-"
            val mappedId = prefix + record.id.take(MAX_FIELD_LENGTH - prefix.length)
            add(record.copy(id = mappedId, categoryId = targetCategory, market = AppMarket.POLAND.code))
        }
    })

private fun validateRemotePrompts(
    records: List<RemotePrompt>,
    knownCategoryIds: Set<String>,
): List<RemotePrompt> =
    records.asSequence()
        .filter { it.active }
        .mapNotNull { record ->
            val id = record.id.trim()
            val text = record.text?.trim().orEmpty()
            val hint = record.hint?.trim().orEmpty()
            val categoryId = record.categoryId?.trim().orEmpty()
            val locale = normalizedRemoteLocale(record.locale)
            val rawMarket = record.market?.trim()?.lowercase()
            val market = if (rawMarket == null) {
                marketCodeForCategory(categoryId)
            } else {
                AppMarket.fromCode(rawMarket)?.code
            }
            if (id.isEmpty() || id.length > MAX_FIELD_LENGTH || categoryId !in knownCategoryIds ||
                text.isEmpty() || text.length > MAX_FIELD_LENGTH ||
                hint.isEmpty() || hint.length > MAX_FIELD_LENGTH || locale == null ||
                (rawMarket != null && market == null)
            ) {
                null
            } else {
                record.copy(
                    id = id,
                    categoryId = categoryId,
                    text = text,
                    hint = hint,
                    locale = locale,
                    market = market,
                )
            }
        }
        .toList()
        .associateBy { Triple(it.locale, it.market, it.id) }
        .values
        .sortedWith(compareBy<RemotePrompt> { it.locale }.thenBy { it.id })
        .toList()

private fun normalizedRemoteLocale(locale: String?): String? {
    val language = locale?.trim()?.substringBefore('-')?.substringBefore('_')?.lowercase()
        ?: AppLocale.POLISH.languageTag
    return language.takeIf { code -> AppLocale.entries.any { it.languageTag == code } }
}

private fun mergeRemotePrompts(
    previous: List<RemotePrompt>,
    incoming: List<RemotePrompt>,
): List<RemotePrompt> {
    val merged = linkedMapOf<Triple<String, String?, String>, RemotePrompt>()
    (previous + incoming).forEach { record ->
        val locale = normalizedRemoteLocale(record.locale) ?: return@forEach
        val key = Triple(locale, record.market, record.id)
        merged[key] = record
    }
    return merged.values.toList()
}

internal fun mergePrompts(bundled: List<Prompt>, remote: List<Prompt>): List<Prompt> {
    val seen = bundled.mapTo(mutableSetOf()) { it.id }
    return bundled + remote.filter { seen.add(it.id) }
}

class InMemoryPromptSnapshotStore : PromptSnapshotStore {
    private var snapshot: String? = null
    override fun read(): String? = snapshot
    override fun write(snapshot: String) {
        this.snapshot = snapshot
    }
}
