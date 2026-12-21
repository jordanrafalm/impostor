package com.impostor.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SeedCatalogParityTest {
    @Test
    fun `New Year category is playable with matching prompt ids in every locale`() {
        var expectedIds: List<String>? = null
        for (locale in listOf("pl", "en", "uk", "ar", "el", "es", "it", "pt", "ro", "fr", "de", "tr")) {
            val repository = SeedCatalogRepository(resource("/seed/prompts-$locale.json"))
            assertTrue(repository.categories().any { it.id == "new_year_2026" }, locale)
            val prompts = repository.prompts(setOf("new_year_2026"))
            assertEquals(25, prompts.size, locale)
            assertEquals(25, prompts.map { it.text.lowercase() }.toSet().size, locale)
            assertTrue(prompts.all { it.text.isNotBlank() && it.hint.isNotBlank() && !it.text.equals(it.hint, ignoreCase = true) }, locale)
            val ids = prompts.map { it.id }
            if (expectedIds == null) expectedIds = ids else assertEquals(expectedIds, ids, locale)
        }
        assertTrue("new_year_2026" !in com.impostor.domain.AlwaysFreeCategoryIds)
    }

    @Test
    fun `removed objects category is absent from every locale`() {
        for (locale in listOf("pl", "en", "uk", "ar", "el", "es", "it", "pt", "ro", "fr", "de", "tr")) {
            val document = Json.parseToJsonElement(resource("/seed/prompts-$locale.json")).jsonObject
            assertTrue(document.getValue("activeCategoryIds").jsonArray.none { it.jsonPrimitive.content == "objects" }, locale)
            assertTrue(document.getValue("categories").jsonArray.none { it.jsonObject.text("id") == "objects" }, locale)
            val repository = SeedCatalogRepository(resource("/seed/prompts-$locale.json"))
            assertTrue(repository.prompts(setOf("objects")).isEmpty(), locale)
        }
    }

    @Test
    fun `Christmas category contains fifty distinct prompts with explicit hints in every locale`() {
        val catalogs = listOf("pl", "en", "uk").map { locale ->
            val json = resource("/seed/prompts-$locale.json")
            val document = Json.parseToJsonElement(json).jsonObject
            assertTrue(document.getValue("activeCategoryIds").jsonArray.any { it.jsonPrimitive.content == "christmas" })
            val category = document.getValue("categories").jsonArray
                .map(JsonElement::jsonObject).single { it.text("id") == "christmas" }
            val entries = category.getValue("prompts").jsonArray
            assertEquals(50, entries.size, locale)
            assertEquals(50, entries.map { it.jsonObject.text("text").lowercase() }.toSet().size, locale)
            entries.forEach {
                val entry = it.jsonObject
                assertTrue(entry.text("text").isNotBlank(), locale)
                assertTrue(entry.text("hint").isNotBlank(), locale)
                assertTrue(!entry.text("text").equals(entry.text("hint"), ignoreCase = true), locale)
            }
            SeedCatalogRepository(json).prompts(setOf("christmas"))
        }
        assertTrue(catalogs.all { it.size == 50 })
        assertEquals(catalogs[0].map { it.id }, catalogs[1].map { it.id })
        assertEquals(catalogs[0].map { it.id }, catalogs[2].map { it.id })
    }

    @Test
    fun `English seed preserves catalog structure and has complete translated content`() {
        val polishJson = resource("/seed/prompts-pl.json")
        val englishJson = resource("/seed/prompts-en.json")
        val polish = Json.parseToJsonElement(polishJson).jsonObject
        val english = Json.parseToJsonElement(englishJson).jsonObject
        val polishCategories = polish.getValue("categories").jsonArray.map(JsonElement::jsonObject)
        val englishCategories = english.getValue("categories").jsonArray.map(JsonElement::jsonObject)

        assertEquals(polish.getValue("schemaVersion"), english.getValue("schemaVersion"))
        assertEquals(polish.getValue("activeCategoryIds"), english.getValue("activeCategoryIds"))
        val removedForeignCategories = setOf("polish_actors", "polish_influencers")
        assertEquals(
            polishCategories.map { it.text("id") }.filterNot { it in removedForeignCategories },
            englishCategories.map { it.text("id") },
            "Foreign celebrity content is not stored in the English catalog",
        )

        val polishCommonCategories = polishCategories.filterNot { it.text("id") in removedForeignCategories }
        for ((polishCategory, englishCategory) in polishCommonCategories.zip(englishCategories)) {
            val categoryId = englishCategory.text("id")
            assertTrue(englishCategory.text("name").isNotBlank(), "$categoryId has a blank name")
            if (categoryId !in setOf("adult", "sex")) {
                assertTrue(
                    polishCategory.text("name") != englishCategory.text("name"),
                    "$categoryId category name was not translated",
                )
            }
            val polishPrompts = polishCategory.getValue("prompts").jsonArray
            val englishPrompts = englishCategory.getValue("prompts").jsonArray
            assertEquals(
                polishPrompts.size,
                englishPrompts.size,
                "$categoryId prompt count must remain stable",
            )
            assertPromptsHaveTextAndHints(categoryId, englishPrompts)
        }

        val activeIds = english.getValue("activeCategoryIds").jsonArray
            .map { it.jsonPrimitive.content }
            .toSet()
        val polishRepository = SeedCatalogRepository(polishJson)
        val englishRepository = SeedCatalogRepository(englishJson)
        val commonActiveIds = activeIds - removedForeignCategories
        assertEquals(
            polishRepository.prompts(commonActiveIds).map { it.id },
            englishRepository.prompts(commonActiveIds).map { it.id },
            "Prompt IDs used by saved game state must remain stable",
        )
        val activeEnglishPrompts = englishRepository.prompts(activeIds)
        assertTrue(activeEnglishPrompts.all { it.text.isNotBlank() && it.hint.isNotBlank() })
        assertEquals(
            englishCategories.filter { it.text("id") in activeIds }.sumOf {
                it.getValue("prompts").jsonArray.size
            },
            activeEnglishPrompts.size,
        )

        assertEquals("Animals", englishCategories.first().text("name"))
        assertEquals("Penguin", activeEnglishPrompts.first().text)
        assertEquals("Antarctica", activeEnglishPrompts.first().hint)
        assertEquals("Departures", englishRepository.prompts(setOf("places")).first().hint)
    }

    @Test
    fun `Ukrainian seed preserves catalog structure and prompt IDs`() {
        val polishJson = resource("/seed/prompts-pl.json")
        val ukrainianJson = resource("/seed/prompts-uk.json")
        val polish = Json.parseToJsonElement(polishJson).jsonObject
        val ukrainian = Json.parseToJsonElement(ukrainianJson).jsonObject
        val polishCategories = polish.getValue("categories").jsonArray.map(JsonElement::jsonObject)
        val ukrainianCategories = ukrainian.getValue("categories").jsonArray.map(JsonElement::jsonObject)

        assertEquals(polish.getValue("schemaVersion"), ukrainian.getValue("schemaVersion"))
        assertEquals(polish.getValue("activeCategoryIds"), ukrainian.getValue("activeCategoryIds"))
        val removedForeignCategories = setOf("polish_actors", "polish_influencers")
        val polishCommonCategories = polishCategories.filterNot { it.text("id") in removedForeignCategories }
        assertEquals(
            polishCommonCategories.map { it.text("id") },
            ukrainianCategories.map { it.text("id") },
            "Foreign celebrity content is not stored in the Ukrainian catalog",
        )
        for ((polishCategory, ukrainianCategory) in polishCommonCategories.zip(ukrainianCategories)) {
            val categoryId = ukrainianCategory.text("id")
            assertTrue(ukrainianCategory.text("name").isNotBlank(), "$categoryId has a blank name")
            val prompts = ukrainianCategory.getValue("prompts").jsonArray
            assertEquals(polishCategory.getValue("prompts").jsonArray.size, prompts.size, "$categoryId prompt count")
            assertPromptsHaveTextAndHints(categoryId, prompts)
        }
        val activeIds = ukrainian.getValue("activeCategoryIds").jsonArray.map { it.jsonPrimitive.content }.toSet()
        val commonActiveIds = activeIds - removedForeignCategories
        assertEquals(
            SeedCatalogRepository(polishJson).prompts(commonActiveIds).map { it.id },
            SeedCatalogRepository(ukrainianJson).prompts(commonActiveIds).map { it.id },
        )
    }

    @Test
    fun `new locale seeds preserve catalog structure and prompt IDs`() {
        val englishJson = resource("/seed/prompts-en.json")
        val english = Json.parseToJsonElement(englishJson).jsonObject
        val englishCategories = english.getValue("categories").jsonArray.map(JsonElement::jsonObject)
        val activeIds = english.getValue("activeCategoryIds").jsonArray
            .map { it.jsonPrimitive.content }
            .toSet()
        val englishIds = SeedCatalogRepository(englishJson).prompts(activeIds).map { it.id }

        for (locale in listOf("ar", "el", "es", "it", "pt", "ro", "fr", "de", "tr")) {
            val localizedJson = resource("/seed/prompts-$locale.json")
            val localized = Json.parseToJsonElement(localizedJson).jsonObject
            val localizedCategories = localized.getValue("categories").jsonArray.map(JsonElement::jsonObject)

            assertEquals(english.getValue("schemaVersion"), localized.getValue("schemaVersion"), locale)
            assertEquals(english.getValue("activeCategoryIds"), localized.getValue("activeCategoryIds"), locale)
            assertEquals(
                englishCategories.map { it.text("id") },
                localizedCategories.map { it.text("id") },
                locale,
            )
            for ((englishCategory, localizedCategory) in englishCategories.zip(localizedCategories)) {
                val categoryId = localizedCategory.text("id")
                assertTrue(localizedCategory.text("name").isNotBlank(), "$locale $categoryId blank name")
                val englishPrompts = englishCategory.getValue("prompts").jsonArray
                val localizedPrompts = localizedCategory.getValue("prompts").jsonArray
                assertEquals(
                    englishPrompts.size,
                    localizedPrompts.size,
                    "$locale $categoryId prompt count",
                )
                assertTrue(
                    localizedPrompts.all { it.promptText().isNotBlank() },
                    "$locale $categoryId contains a blank prompt",
                )
                if (locale in setOf("fr", "de", "tr")) {
                    assertPromptsHaveTextAndHints("$locale $categoryId", localizedPrompts)
                    localizedPrompts.forEachIndexed { index, element ->
                        val prompt = element.jsonObject
                        val text = prompt.text("text").trim()
                        val hint = prompt.text("hint").trim()
                        assertTrue(!text.equals(hint, ignoreCase = true), "$locale $categoryId ${index + 1} reveals the word")
                        assertTrue("<unk>" !in text && "<unk>" !in hint, "$locale $categoryId ${index + 1} unknown token")
                        assertTrue(text.length <= 200 && hint.length <= 200, "$locale $categoryId ${index + 1} excessive length")
                    }
                    if (categoryId == "international_stars") {
                        assertEquals(
                            englishPrompts.map { it.promptText() },
                            localizedPrompts.map { it.promptText() },
                            "$locale must preserve international names",
                        )
                    }
                }
            }
            assertEquals(
                englishIds,
                SeedCatalogRepository(localizedJson).prompts(activeIds).map { it.id },
                locale,
            )
        }
    }

    @Test
    fun `French German and Turkish prompts are distinct within every seed category`() {
        for (locale in listOf("fr", "de", "tr")) {
            val document = Json.parseToJsonElement(resource("/seed/prompts-$locale.json")).jsonObject
            for (category in document.getValue("categories").jsonArray.map(JsonElement::jsonObject)) {
                val categoryId = category.text("id")
                val texts = category.getValue("prompts").jsonArray.map {
                    it.promptText().trim().lowercase()
                }
                assertEquals(texts.size, texts.toSet().size, "$locale $categoryId has duplicate prompt text")
            }
        }
    }

    @Test
    fun `reviewed translations retain their English source positions and meaningful clues`() {
        val cases = listOf(
            TranslationCase("fr", "professions", "Director", "Réalisateur", "Action !"),
            TranslationCase("fr", "professions", "Manager", "Directeur", "Personnel"),
            TranslationCase("fr", "professions", "Train conductor", "Contrôleur de train", "Billets"),
            TranslationCase("fr", "professions", "Train driver", "Conducteur de train", "Locomotive"),
            TranslationCase("fr", "nature", "Morning", "Matin", "Lever du soleil"),
            TranslationCase("fr", "nature", "Noon", "Midi", "12 heures"),
            TranslationCase("fr", "technology", "File", "Fichier", "Document"),
            TranslationCase("fr", "technology", "Folder", "Dossier", "Répertoire"),
            TranslationCase("fr", "food", "Chicken soup", "Soupe de poulet", "Bouillon"),
            TranslationCase("fr", "food", "Pierogi", "Pierogi", "Farce"),
            TranslationCase("fr", "music", "Grand piano", "Piano à queue", "88 touches"),
            TranslationCase("fr", "music", "Chorus", "Refrain", "Paroles répétées"),
            TranslationCase("fr", "music", "Choir", "Chœur", "Voix"),
            TranslationCase("fr", "music", "Record", "Disque", "Album"),
            TranslationCase("fr", "music", "Recording", "Enregistrement", "Studio"),
            TranslationCase("fr", "international_stars", "Oprah Winfrey", "Oprah Winfrey", "Talk-show"),
            TranslationCase("de", "food", "Apple fritters", "Apfelküchlein", "Backteig"),
            TranslationCase("de", "sports", "Diving", "Wasserspringen", "Sprungbrett"),
            TranslationCase("de", "sports", "Scuba diving", "Tauchen", "Tauchausrüstung"),
            TranslationCase("de", "nature", "Sea", "Meer", "Wellen"),
            TranslationCase("de", "nature", "Lake", "See", "Süßwasser"),
            TranslationCase("de", "music", "Chorus", "Refrain", "Wiederholte Liedzeile"),
            TranslationCase("de", "music", "Choir", "Chor", "Stimmen"),
            TranslationCase("de", "music", "Rehearsal", "Probe", "Übung"),
            TranslationCase("de", "music", "Sample", "Sample", "Kurzer Ausschnitt"),
            TranslationCase("de", "music", "Record", "Schallplatte", "Album"),
            TranslationCase("de", "music", "Recording", "Aufzeichnung", "Studio"),
            TranslationCase("tr", "everyday", "Doing laundry", "Çamaşır yıkamak", "Çamaşır sepeti"),
            TranslationCase("tr", "everyday", "Hanging up laundry", "Çamaşır asmak", "Çamaşır ipi"),
            TranslationCase("tr", "everyday", "Dead phone", "Şarjı bitmiş telefon", "Pil"),
            TranslationCase("tr", "music", "Drum kit", "Bateri", "Vurmalı çalgılar"),
            TranslationCase("tr", "music", "Record", "Plak", "Albüm"),
            TranslationCase("tr", "music", "Recording", "Kayıt", "Stüdyo"),
            TranslationCase("tr", "technology", "Hard drive", "Sabit disk", "Depolama"),
            TranslationCase("tr", "fantasy", "Magic wand", "Sihirli değnek", "Büyülü sözler"),
            TranslationCase("tr", "fantasy", "Magic ring", "Sihirli yüzük", "Parmak"),
            TranslationCase("tr", "fantasy", "Helper robot", "Yardımcı robot", "Yapay"),
            TranslationCase("tr", "fantasy", "Magic portal", "Sihirli geçit", "Kapı"),
            TranslationCase("tr", "fantasy", "Enchanted object", "Büyülü nesne", "Efsun"),
            TranslationCase("tr", "fantasy", "Star portal", "Yıldız geçidi", "Uzaya geçit"),
        )
        val documents = (listOf("en") + cases.map { it.locale }).distinct().associateWith { locale ->
            Json.parseToJsonElement(resource("/seed/prompts-$locale.json")).jsonObject
        }
        fun prompts(locale: String, categoryId: String): JsonArray =
            documents.getValue(locale).getValue("categories").jsonArray
                .map(JsonElement::jsonObject)
                .single { it.text("id") == categoryId }
                .getValue("prompts").jsonArray

        for (case in cases) {
            val source = prompts("en", case.category)
            val index = source.indexOfFirst { it.promptText() == case.sourceText }
            assertTrue(index >= 0, "Missing source prompt in ${case.category}")
            val translated = prompts(case.locale, case.category)[index].jsonObject
            assertEquals(case.text, translated.text("text"), "${case.locale} ${case.category} ${index + 1}")
            assertEquals(case.hint, translated.text("hint"), "${case.locale} ${case.category} ${index + 1}")
        }
    }

    private data class TranslationCase(
        val locale: String,
        val category: String,
        val sourceText: String,
        val text: String,
        val hint: String,
    )

    @Test
    fun `market catalog follows the app language and keeps country categories premium`() {
        val marketJson = resource("/seed/market-prompts.json")
        val expectedMarkets = mapOf(
            AppLocale.POLISH to AppMarket.POLAND,
            AppLocale.GREEK to AppMarket.GREECE,
            AppLocale.UKRAINIAN to AppMarket.UKRAINE,
            AppLocale.ITALIAN to AppMarket.ITALY,
            AppLocale.ROMANIAN to AppMarket.ROMANIA,
            AppLocale.SPANISH to AppMarket.SPAIN,
            AppLocale.PORTUGUESE to AppMarket.PORTUGAL,
            AppLocale.ENGLISH to AppMarket.UNITED_STATES,
            AppLocale.ARABIC to AppMarket.EGYPT,
            AppLocale.FRENCH to AppMarket.FRANCE,
            AppLocale.GERMAN to AppMarket.GERMANY,
            AppLocale.TURKISH to AppMarket.TURKEY,
        )
        for ((locale, market) in expectedMarkets) {
            val expectedActorId = "actors-${market.code}"
            val expectedCreatorId = "influencers-${market.code}"
            assertEquals(market, marketForAppLocale(locale))
            val repository = SeedCatalogRepository(
                resource("/seed/prompts-${locale.languageTag}.json"),
                marketJson,
                locale,
            )
            val categories = repository.categories()
            val actor = categories.single { it.id == expectedActorId }
            val creators = categories.single { it.id == expectedCreatorId }
            assertTrue(actor.displayName.contains(market.displayName), "${locale.languageTag} $expectedActorId")
            assertTrue(creators.displayName.contains(market.displayName), "${locale.languageTag} $expectedCreatorId")
            assertTrue(categories.none { it.id == "polish_actors" || it.id == "polish_influencers" })
            assertTrue(expectedActorId !in com.impostor.domain.AlwaysFreeCategoryIds)
            assertTrue(expectedCreatorId !in com.impostor.domain.AlwaysFreeCategoryIds)
            for (categoryId in listOf(expectedActorId, expectedCreatorId)) {
                val prompts = repository.prompts(setOf(categoryId))
                assertTrue(prompts.size >= 25, "$locale $market $categoryId must have at least 25 prompts")
                assertEquals(prompts.size, prompts.map { it.id }.toSet().size)
                assertEquals(prompts.size, prompts.map { it.text }.toSet().size)
                assertTrue(prompts.all { it.text.isNotBlank() && it.hint.isNotBlank() && it.hint != it.text })
                assertTrue(prompts.all { it.id.startsWith("$categoryId-") })
                assertTrue(prompts.all { it.id.isNotBlank() })
            }
        }
        assertEquals(12, expectedMarkets.size)
    }

    @Test
    fun `legacy country catalogs remain hidden but available for restored sessions`() {
        val repository = SeedCatalogRepository(
            resource("/seed/prompts-en.json"),
            resource("/seed/market-prompts.json"),
            AppLocale.ENGLISH,
        )

        assertTrue(repository.categories().none { it.id == "polish_actors" || it.id == "polish_influencers" })
        assertTrue(repository.categories().any { it.id == "actors-us" })
        assertTrue(repository.categories().none { it.id == "actors-gr" || it.id == "actors-br" })
        val compatibilityIds = repository.legacySessionCategories().map { it.id }.toSet()
        assertTrue("polish_actors" in compatibilityIds)
        assertTrue("polish_influencers" in compatibilityIds)
        assertTrue("actors-gr" in compatibilityIds)
        assertTrue("actors-br" in compatibilityIds)
        assertTrue("actors-us" !in compatibilityIds)
        val restoredActorPrompts = repository.prompts(setOf("polish_actors"))
        assertTrue(restoredActorPrompts.size >= 20)
        assertTrue(restoredActorPrompts.all { it.categoryId == "polish_actors" && it.hint.isNotBlank() })
        assertTrue(repository.legacySessionCategories().any { it.id == "actors-gr" })
        val restoredGreekActorPrompts = repository.prompts(setOf("actors-gr"))
        assertTrue(restoredGreekActorPrompts.size >= 25)
        assertTrue(restoredGreekActorPrompts.all { it.categoryId == "actors-gr" })
        assertTrue(restoredGreekActorPrompts.first().text.any { it in 'Α'..'ω' })
        assertTrue(restoredGreekActorPrompts.first().hint.any { it in 'Α'..'ω' })
    }

    @Test
    fun `explicit market prompt IDs survive reordering and insertion`() {
        val originalJson = resource("/seed/market-prompts.json")
        val originalRepository = SeedCatalogRepository(
            resource("/seed/prompts-el.json"),
            originalJson,
            AppLocale.GREEK,
        )
        val originalPrompts = originalRepository.prompts(setOf("actors-gr")).associateBy { it.id }

        val root = Json.parseToJsonElement(originalJson).jsonObject
        val markets = root.getValue("markets").jsonObject
        val greekCategories = markets.getValue("gr").jsonArray
        val actorIndex = greekCategories.indexOfFirst { it.jsonObject.text("id") == "actors-gr" }
        val actor = greekCategories[actorIndex].jsonObject
        val inserted = JsonObject(
            mapOf(
                "id" to JsonPrimitive("actors-gr-stable-inserted"),
                "text" to JsonPrimitive("Inserted Guest"),
                "hint" to JsonPrimitive("Greek cinema"),
            ),
        )
        val changedActor = JsonObject(
            actor.toMutableMap().apply {
                put("prompts", JsonArray(listOf(inserted) + actor.getValue("prompts").jsonArray.reversed()))
            },
        )
        val changedCategories = JsonArray(greekCategories.mapIndexed { index, category ->
            if (index == actorIndex) changedActor else category
        })
        val changedMarkets = JsonObject(markets.toMutableMap().apply { put("gr", changedCategories) })
        val changedJson = JsonObject(root.toMutableMap().apply { put("markets", changedMarkets) }).toString()
        val changedRepository = SeedCatalogRepository(
            resource("/seed/prompts-el.json"),
            changedJson,
            AppLocale.GREEK,
        )
        val changedPrompts = changedRepository.prompts(setOf("actors-gr")).associateBy { it.id }

        assertEquals(originalPrompts.keys, changedPrompts.keys - inserted.getValue("id").jsonPrimitive.content)
        originalPrompts.forEach { (id, prompt) ->
            assertEquals(prompt.text, changedPrompts.getValue(id).text)
        }
        assertEquals("Inserted Guest", changedPrompts.getValue("actors-gr-stable-inserted").text)
    }

    @Test
    fun `market names and clue phrases use native scripts and localized wording`() {
        val marketJson = resource("/seed/market-prompts.json")
        fun repository(locale: AppLocale) = SeedCatalogRepository(
            resource("/seed/prompts-${locale.languageTag}.json"),
            marketJson,
            locale,
        )

        assertEquals("Μελίνα Μερκούρη", repository(AppLocale.GREEK)
            .prompts(setOf("actors-gr")).first().text)
        assertEquals("Богдан Ступка", repository(AppLocale.UKRAINIAN)
            .prompts(setOf("actors-ua")).first().text)
        assertEquals("عادل إمام", repository(AppLocale.ARABIC)
            .prompts(setOf("actors-eg")).first().text)
        val polishActorsInEnglish = repository(AppLocale.ENGLISH)
            .prompts(setOf("actors-pl"))
        assertEquals(
            "Robert Więckiewicz",
            polishActorsInEnglish.first { it.id == "actors-pl-robert-wieckiewicz" }.text,
        )
        assertEquals(
            "Wałęsa",
            polishActorsInEnglish.first { it.id == "actors-pl-robert-wieckiewicz" }.hint,
        )

        val greekPrompts = repository(AppLocale.GREEK).prompts(setOf("actors-gr"))
        assertEquals("Ελληνικός κινηματογράφος", greekPrompts.first { it.text == "Αλίκη Βουγιουκλάκη" }.hint)
        assertEquals("Γνωστός/ή για: The Last Note", greekPrompts.first { it.text == "Χρήστος Λούλης" }.hint)
    }

    @Test
    fun `market prompt data stores a single canonical language per country`() {
        val marketJson = resource("/seed/market-prompts.json")
        val marketDocument = Json.parseToJsonElement(marketJson).jsonObject
            .getValue("markets").jsonObject
        val expectedMarketCodes = setOf("pl", "gr", "ua", "it", "ro", "es", "pt", "us", "eg", "fr", "de", "tr")
        val legacyMarketCodes = setOf("br", "gb", "sa")
        val originalTailIds = mapOf(
            "actors-pl" to "actors-pl-weronika-rosati",
            "influencers-pl" to "influencers-pl-remigiusz-wierzgon",
            "actors-gr" to "actors-gr-nikos-kourkoulos",
            "influencers-gr" to "influencers-gr-panos-dent",
            "actors-ua" to "actors-ua-dmytro-linartovych",
            "influencers-ua" to "influencers-ua-dasha-astafieva",
            "actors-it" to "actors-it-alessandro-gassmann",
            "influencers-it" to "influencers-it-dario-moccia",
            "actors-ro" to "actors-ro-sebastian-stan",
            "influencers-ro" to "influencers-ro-mikey-hash",
            "actors-es" to "actors-es-blanca-suarez",
            "influencers-es" to "influencers-es-alexby11",
            "actors-pt" to "actors-pt-alexandra-lencastre",
            "influencers-pt" to "influencers-pt-tiagovski",
            "actors-br" to "actors-br-paulo-gustavo",
            "influencers-br" to "influencers-br-mari-maria",
            "actors-gb" to "actors-gb-florence-pugh",
            "influencers-gb" to "influencers-gb-alfie-deyes",
            "actors-us" to "actors-us-scarlett-johansson",
            "influencers-us" to "influencers-us-mark-rober",
            "actors-eg" to "actors-eg-mohamed-henedy",
            "influencers-eg" to "influencers-eg-yara-aziz",
            "actors-sa" to "actors-sa-hassan-al-balam",
            "influencers-sa" to "influencers-sa-abdulaziz-al-jasser",
        )
        assertEquals(expectedMarketCodes + legacyMarketCodes, marketDocument.keys)
        assertEquals(expectedMarketCodes.size, AppLocale.entries.size)

        for ((marketCode, categories) in marketDocument) {
            assertEquals(2, categories.jsonArray.size, "$marketCode must contain actor and influencer categories")
            for (kind in listOf("actors", "influencers")) {
                val categoryId = "$kind-$marketCode"
                val category = categories.jsonArray.single {
                    it.jsonObject.text("id") == categoryId
                }.jsonObject
                assertEquals(kind, category.text("kind"), "$marketCode $kind category kind")
                val prompts = category.getValue("prompts").jsonArray
                assertTrue(prompts.size >= 25, "$marketCode $categoryId must have at least 25 prompts")
                val ids = prompts.map { it.jsonObject.text("id") }
                val names = prompts.map { it.jsonObject.text("text").trim().lowercase() }
                val oldPoolSize = if (marketCode == "pl") 28 else 12
                assertEquals(prompts.size, ids.toSet().size, "$marketCode $categoryId IDs must be unique")
                assertEquals(prompts.size, names.toSet().size, "$marketCode $categoryId names must be distinct")
                assertTrue(ids.all { it.startsWith("$categoryId-") }, "$marketCode $categoryId IDs must be stable and scoped")
                originalTailIds[categoryId]?.let { oldTailId ->
                    assertEquals(oldTailId, ids[oldPoolSize - 1], "$marketCode $categoryId must retain its old order")
                }
                assertTrue(prompts.all {
                    val prompt = it.jsonObject
                    prompt.text("text").isNotBlank() &&
                        prompt.text("hint").isNotBlank() &&
                        prompt.text("hint").trim() != prompt.text("text").trim()
                }, "$marketCode $categoryId prompts need useful nonempty hints")
            }
            for (jsonCategory in categories.jsonArray) {
                val prompts = jsonCategory.jsonObject.getValue("prompts").jsonArray
                assertTrue(prompts.all {
                    it.jsonObject.text("id").isNotBlank() &&
                        it.jsonObject.text("text").isNotBlank() &&
                        it.jsonObject.text("hint").isNotBlank() &&
                        it.jsonObject.keys == setOf("id", "text", "hint")
                }, "$marketCode must persist each prompt once in its canonical language")
                assertEquals(
                    prompts.size,
                    prompts.map { it.jsonObject.text("id") }.toSet().size,
                    "$marketCode prompt IDs must be unique within category",
                )
            }
        }

        for (locale in AppLocale.entries) {
            val market = marketForAppLocale(locale)
            assertTrue(market.code in expectedMarketCodes)
            val repository = SeedCatalogRepository(
                resource("/seed/prompts-${locale.languageTag}.json"),
                marketJson,
                locale,
            )
            val activeIds = repository.categories().map { it.id }.toSet()
            assertTrue("actors-${market.code}" in activeIds)
            assertTrue("influencers-${market.code}" in activeIds)
            assertTrue(activeIds.none { id ->
                id.startsWith("actors-") && id != "actors-${market.code}" ||
                    id.startsWith("influencers-") && id != "influencers-${market.code}"
            }, "${locale.languageTag} exposes only its language-matched country categories")
            val sourcePrompts = marketDocument.getValue(market.code).jsonArray
                .flatMap { it.jsonObject.getValue("prompts").jsonArray }
                .associate { it.jsonObject.text("id") to it.jsonObject.text("hint") }
            val actualPrompts = repository.prompts(setOf("actors-${market.code}", "influencers-${market.code}"))
            assertEquals(sourcePrompts, actualPrompts.associate { it.id to it.hint })
        }
    }

    private fun assertPromptsHaveTextAndHints(categoryId: String, prompts: JsonArray) {
        val texts = prompts.map { it.promptText() }
        prompts.forEachIndexed { index, prompt ->
            assertTrue(
                prompt is JsonObject,
                "$categoryId prompt ${index + 1} must be a structured prompt with a clue",
            )
            val text = texts[index]
            val hint = prompt.jsonObjectOrNull()?.get("hint")?.jsonPrimitive?.content
                ?: texts[(index + 1) % texts.size]
            assertTrue(text.isNotBlank(), "$categoryId prompt ${index + 1} has blank text")
            assertTrue(hint.isNotBlank(), "$categoryId prompt ${index + 1} has blank hint")
        }
    }

    private fun JsonElement.promptText(): String =
        jsonObjectOrNull()?.get("text")?.jsonPrimitive?.content ?: jsonPrimitive.content

    private fun JsonElement.jsonObjectOrNull(): JsonObject? =
        (this as? JsonObject)

    private fun JsonObject.text(key: String): String = getValue(key).jsonPrimitive.content

    private fun resource(path: String): String =
        requireNotNull(javaClass.getResourceAsStream(path)) { "Missing catalog resource: $path" }
            .bufferedReader()
            .use { it.readText() }
}
