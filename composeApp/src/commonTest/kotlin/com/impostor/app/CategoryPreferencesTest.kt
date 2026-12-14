package com.impostor.app

import com.impostor.domain.AnalyticsEvent
import com.impostor.domain.AnalyticsService
import com.impostor.domain.Entitlement
import com.impostor.domain.EntitlementSource
import com.impostor.domain.SubscriptionState
import com.impostor.domain.TrialState
import com.impostor.data.AppLocale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CategoryPreferencesTest {
    @Test
    fun `game start reports only nonblank selected categories`() {
        val events = mutableListOf<Pair<AnalyticsEvent, Map<String, String>>>()
        val analytics = object : AnalyticsService {
            override fun log(event: AnalyticsEvent, parameters: Map<String, String>) {
                events += event to parameters
            }

            override fun logAppLanguage(language: String) = true
        }

        reportGameStartedCategories(emptySet(), analytics)
        reportGameStartedCategories(
            setOf("", " ", "animals", "adult", "actors-pl", "influencers-pl", "actors-us", "influencers-eg"),
            analytics,
        )

        assertEquals(
            setOf(
                AnalyticsEvent.GAME_STARTED_CATEGORY to mapOf("category_id" to "animals"),
                AnalyticsEvent.GAME_STARTED_CATEGORY to mapOf("category_id" to "adult"),
                AnalyticsEvent.GAME_STARTED_CATEGORY to mapOf("category_id" to "actors-us"),
                AnalyticsEvent.GAME_STARTED_CATEGORY to mapOf("category_id" to "influencers-eg"),
                AnalyticsEvent.GAME_STARTED_CATEGORY to mapOf("category_id" to "polish_actors"),
                AnalyticsEvent.GAME_STARTED_CATEGORY to mapOf("category_id" to "polish_influencers"),
            ),
            events.toSet(),
        )
        assertEquals(6, events.size)
    }

    @Test
    fun `market migration persists the normalized selection instead of an empty intersection`() {
        var persisted: Set<String>? = null

        val selected = normalizeAndPersistSelectedCategoryIds(
            selectedCategoryIds = setOf("actors-us"),
            categoryIdsInCatalogOrder = listOf("animals", "actors-gr", "influencers-gr"),
            locale = AppLocale.GREEK,
            persist = { persisted = it },
        )

        assertEquals(setOf("actors-gr"), selected)
        assertEquals(selected, persisted)
        assertTrue(persisted!!.isNotEmpty())
    }

    @Test
    fun `debug access unlocks categories without consuming trial games`() {
        val locked = Entitlement(state = SubscriptionState.LOCKED, source = EntitlementSource.LOCAL_CACHE)
        val exhausted = TrialState(startedGames = 5)
        assertTrue(allCategoriesAvailable(true, exhausted, locked))
        assertFalse(shouldRecordCategoryTrial(true, setOf("adult"), locked))
        assertFalse(allCategoriesAvailable(false, exhausted, locked))
        assertTrue(shouldRecordCategoryTrial(false, setOf("adult"), locked))
        assertFalse(shouldRecordCategoryTrial(false, setOf("animals"), locked))
        assertTrue(allCategoriesAvailable(false, TrialState(startedGames = 0), locked))
        val premium = Entitlement(state = SubscriptionState.ACTIVE, source = EntitlementSource.STORE)
        assertTrue(allCategoriesAvailable(false, exhausted, premium))
        assertFalse(shouldRecordCategoryTrial(false, setOf("adult"), premium))
    }

    @Test
    fun `should decode all saved category ids before catalog migration`() {
        assertEquals(
            setOf("animals", "places", "sports"),
            decodeSelectedCategoryIds(
                encodeSelectedCategoryIds(setOf("sports", "animals", "places")),
                legacyId = null,
            ),
        )
    }

    @Test
    fun `should migrate multiple saved categories using catalog order and ignore invalid ids`() {
        val decoded = decodeSelectedCategoryIds(
            encodedIds = "places,unknown,sports",
            legacyId = null,
        )

        assertEquals(
            setOf("sports"),
            normalizeSelectedCategoryIds(
                selectedCategoryIds = decoded.orEmpty(),
                categoryIdsInCatalogOrder = listOf("sports", "animals", "places"),
            ),
        )
    }

    @Test
    fun `should preserve an empty selection and default invalid selections to animals`() {
        val catalogOrder = listOf("sports", "animals", "places")

        assertEquals(emptySet(), normalizeSelectedCategoryIds(emptySet(), catalogOrder))
        assertEquals(setOf("animals"), normalizeSelectedCategoryIds(setOf("unknown"), catalogOrder))
        assertEquals(setOf("animals"), normalizeSelectedCategoryIds(setOf("objects"), catalogOrder))
    }

    @Test
    fun `should migrate a legacy single category preference`() {
        assertEquals(setOf("places"), decodeSelectedCategoryIds(encodedIds = null, legacyId = "places"))
    }

    @Test
    fun `should migrate legacy celebrity selections to the country derived from app language`() {
        assertEquals(
            setOf("actors-us"),
            normalizeSelectedCategoryIds(
                selectedCategoryIds = setOf("polish_actors"),
                categoryIdsInCatalogOrder = listOf("animals", "actors-us", "influencers-us"),
                locale = AppLocale.ENGLISH,
            ),
        )
        assertEquals(
            setOf("influencers-pt"),
            normalizeSelectedCategoryIds(
                selectedCategoryIds = setOf("polish_influencers"),
                categoryIdsInCatalogOrder = listOf("animals", "actors-pt", "influencers-pt"),
                locale = AppLocale.PORTUGUESE,
            ),
        )
        assertEquals(
            setOf("actors-us"),
            normalizeSelectedCategoryIds(
                selectedCategoryIds = setOf("actors-br"),
                categoryIdsInCatalogOrder = listOf("animals", "actors-us", "influencers-us"),
                locale = AppLocale.ENGLISH,
            ),
        )
    }

    @Test
    fun `new languages migrate celebrity selection to their local market`() {
        listOf(
            AppLocale.FRENCH to "fr",
            AppLocale.GERMAN to "de",
            AppLocale.TURKISH to "tr",
        ).forEach { (locale, market) ->
            assertEquals(
                setOf("actors-$market"),
                normalizeSelectedCategoryIds(
                    setOf("polish_actors"),
                    listOf("animals", "actors-$market", "influencers-$market"),
                    locale,
                ),
            )
            assertEquals(
                setOf("influencers-$market"),
                normalizeSelectedCategoryIds(
                    setOf("influencers-us"),
                    listOf("animals", "actors-$market", "influencers-$market"),
                    locale,
                ),
            )
        }
    }

    @Test
    fun `should preserve an intentionally empty category set`() {
        assertEquals(emptySet(), decodeSelectedCategoryIds(encodedIds = "", legacyId = "places"))
    }

    @Test
    fun `should select one category or clear it when tapped again`() {
        assertEquals(setOf("sports"), toggleCategorySelection(setOf("animals", "places"), "sports"))
        assertEquals(emptySet(), toggleCategorySelection(setOf("animals"), "animals"))
    }
}
