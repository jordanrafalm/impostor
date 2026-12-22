package com.impostor.data

import com.impostor.domain.CatalogRepository
import com.impostor.domain.Category
import com.impostor.domain.Prompt
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

internal class SyncedCatalogRepositoryTest {
    private val bundled = object : CatalogRepository {
        override fun categories() = listOf(Category("animals", "Zwierzęta", "paw"))
        override fun prompts(categoryIds: Set<String>) =
            listOf(Prompt("animals-001", "animals", "Kot", "Mleko")).filter { it.categoryId in categoryIds }
    }

    private class FakeSource(var result: () -> List<RemotePrompt>) : RemotePromptSource {
        override suspend fun fetchPrompts() = result()
    }

    private class FakeStore(var value: String? = null, var failWrite: Boolean = false) : PromptSnapshotStore {
        override fun read() = value
        override fun write(snapshot: String) {
            if (failWrite) error("disk full")
            value = snapshot
        }
    }

    private fun remote(
        id: String,
        category: String? = "animals",
        text: String? = "Wydra",
        hint: String? = "Rzeka",
        active: Boolean = true,
        locale: String? = null,
        market: String? = null,
    ) = RemotePrompt(id, category, text, hint, active, locale, market)

    private fun ids(repository: CatalogRepository) = repository.prompts(setOf("animals")).map { it.id }

    private val legacyCelebrityCatalog = object : CatalogRepository {
        override fun categories() = listOf(
            Category("actors-us", "US actors", "sparkles"),
            Category("actors-pl", "Polish actors", "sparkles"),
            Category("actors-gr", "Greek actors", "sparkles"),
            Category("polish_actors", "Legacy Polish actors", "sparkles"),
            Category("polish_influencers", "Legacy Polish creators", "sparkles"),
        )

        override fun prompts(categoryIds: Set<String>) = categories().map { category ->
            Prompt("${category.id}-bundled", category.id, "${category.id} bundled", "bundled clue")
        }.filter { it.categoryId in categoryIds }
    }

    @Test
    fun `should merge valid remote prompts after bundled prompts`() = runTest {
        val repository = SyncedCatalogRepository(
            bundled,
            FakeSource { listOf(remote("r2"), remote("r1")) },
            FakeStore(),
            AppLocale.POLISH,
        )

        repository.refresh()

        assertEquals(listOf("animals-001", "r1", "r2"), ids(repository))
    }

    @Test
    fun `should keep bundled gameplay available when Firebase is not configured`() = runTest {
        val source = FirestorePromptSource { error("Firebase is not configured") }
        val repository = SyncedCatalogRepository(bundled, source, FakeStore(), AppLocale.POLISH)

        assertEquals(listOf("animals-001"), ids(repository))
        assertTrue(repository.refresh().isFailure)
        assertEquals(listOf("animals-001"), ids(repository))
    }

    @Test
    fun `should not duplicate ids across repeated syncs or with bundled prompts`() = runTest {
        val source = FakeSource { listOf(remote("animals-001", text = "Inny"), remote("r1"), remote("r1")) }
        val repository = SyncedCatalogRepository(bundled, source, FakeStore(), AppLocale.POLISH)

        repository.refresh()
        repository.refresh()

        assertEquals(listOf("animals-001", "r1"), ids(repository))
        assertEquals("Kot", repository.prompts(setOf("animals")).first().text)
    }

    @Test
    fun `should replace cached same-locale remote prompt with the latest valid record`() = runTest {
        val store = FakeStore()
        var records = listOf(remote("r1", text = "Stary tekst", hint = "Stara podpowiedź"))
        val source = FakeSource { records }
        val repository = SyncedCatalogRepository(bundled, source, store, AppLocale.POLISH)
        repository.refresh()

        records = listOf(remote("r1", text = "Nowszy tekst", hint = "Nowa podpowiedź"))
        assertTrue(repository.refresh().isSuccess)

        assertEquals("Nowszy tekst", repository.prompts(setOf("animals")).last().text)
        val restarted = SyncedCatalogRepository(bundled, FakeSource { error("offline") }, store, AppLocale.POLISH)
        assertEquals("Nowszy tekst", restarted.prompts(setOf("animals")).last().text)
    }

    @Test
    fun `should ignore inactive and invalid remote records`() = runTest {
        val source = FakeSource {
            listOf(
                remote("ok"), remote("off", active = false), remote("cat", category = "unknown"),
                remote("nocat", category = null), remote("blank", text = " "), remote("nohint", hint = null),
            )
        }
        val repository = SyncedCatalogRepository(bundled, source, FakeStore(), AppLocale.POLISH)

        repository.refresh()

        assertEquals(listOf("animals-001", "ok"), ids(repository))
    }

    @Test
    fun `should reuse persisted snapshot after restart without network`() = runTest {
        val store = FakeStore()
        SyncedCatalogRepository(bundled, FakeSource { listOf(remote("r1")) }, store, AppLocale.POLISH).refresh()

        val restarted = SyncedCatalogRepository(bundled, FakeSource { error("offline") }, store, AppLocale.POLISH)

        assertEquals(listOf("animals-001", "r1"), ids(restarted))
        restarted.refresh()
        assertEquals(listOf("animals-001", "r1"), ids(restarted))
    }

    @Test
    fun `should keep last valid snapshot when fetch fails or returns only invalid data`() = runTest {
        val store = FakeStore()
        val source = FakeSource { listOf(remote("r1")) }
        val repository = SyncedCatalogRepository(bundled, source, store, AppLocale.POLISH)
        assertTrue(repository.refresh().isSuccess)
        val saved = store.value

        source.result = { error("offline") }
        assertTrue(repository.refresh().isFailure)
        source.result = { listOf(remote("bad", text = "")) }
        assertTrue(repository.refresh().isSuccess)

        assertEquals(listOf("animals-001", "r1"), ids(repository))
        assertEquals(saved, store.value)
    }

    @Test
    fun `should keep cached prompts when later response omits or deactivates them`() = runTest {
        val store = FakeStore()
        val source = FakeSource { listOf(remote("r1"), remote("r2")) }
        val repository = SyncedCatalogRepository(bundled, source, store, AppLocale.POLISH)
        repository.refresh()

        source.result = { listOf(remote("r1", active = false), remote("r3")) }
        repository.refresh()

        val expected = listOf("animals-001", "r1", "r2", "r3")
        assertEquals(expected, ids(repository))
        assertEquals(expected, ids(SyncedCatalogRepository(bundled, FakeSource { error("offline") }, store, AppLocale.POLISH)))
    }

    @Test
    fun `should fall back to bundled prompts when cache is corrupt or write fails`() = runTest {
        val corrupt = SyncedCatalogRepository(bundled, FakeSource { emptyList() }, FakeStore("{not json"), AppLocale.POLISH)
        assertEquals(listOf("animals-001"), ids(corrupt))

        val failing = SyncedCatalogRepository(bundled, FakeSource { listOf(remote("r1")) }, FakeStore(failWrite = true), AppLocale.POLISH)
        assertTrue(failing.refresh().isFailure)
        assertEquals(listOf("animals-001"), ids(failing))
    }

    @Test
    fun `should not change prompt lists already handed out`() = runTest {
        val repository = SyncedCatalogRepository(bundled, FakeSource { listOf(remote("r1")) }, FakeStore(), AppLocale.POLISH)
        val before = repository.prompts(setOf("animals"))

        repository.refresh()

        assertEquals(listOf("animals-001"), before.map { it.id })
    }

    @Test
    fun `should propagate cancellation from remote source`() = runTest {
        val repository = SyncedCatalogRepository(bundled, FakeSource { throw CancellationException("stop") }, FakeStore(), AppLocale.POLISH)

        assertFailsWith<CancellationException> { repository.refresh() }
        assertTrue(ids(repository) == listOf("animals-001"))
    }

    @Test
    fun `should keep untagged and Polish remote prompts out of the English catalog`() = runTest {
        // Given
        val store = FakeStore()
        val source = FakeSource {
            listOf(
                remote("untagged"),
                remote("polish", text = "Wydra", locale = "pl-PL"),
                remote("english", text = "Otter", hint = "River", locale = "en-GB"),
            )
        }
        val repository = SyncedCatalogRepository(bundled, source, store, AppLocale.ENGLISH)

        // When
        repository.refresh()

        // Then
        assertEquals(listOf("animals-001", "english"), ids(repository))
        assertEquals("Otter", repository.prompts(setOf("animals")).last().text)
    }

    @Test
    fun `new languages match remote records by language and reject unsupported locales`() = runTest {
        val source = FakeSource {
            listOf(
                remote("fr-record", locale = "fr-CA"),
                remote("de-record", locale = "de-AT"),
                remote("tr-record", locale = "tr-CY"),
                remote("unknown-record", locale = "ja-JP"),
                remote("untagged"),
            )
        }
        val store = FakeStore()
        val cases = listOf(
            AppLocale.FRENCH to "fr-record",
            AppLocale.GERMAN to "de-record",
            AppLocale.TURKISH to "tr-record",
        )
        cases.forEachIndexed { index, (locale, id) ->
            val repository = SyncedCatalogRepository(bundled, source, store, locale)
            assertEquals(if (index == 0) listOf("animals-001") else listOf("animals-001", id), ids(repository))
            assertTrue(repository.refresh().isSuccess)
            assertEquals(listOf("animals-001", id), ids(repository))
            val offline = SyncedCatalogRepository(bundled, FakeSource { error("offline") }, store, locale)
            assertEquals(listOf("animals-001", id), ids(offline))
        }
        assertTrue(store.value.orEmpty().contains("fr-record"))
        assertTrue(!store.value.orEmpty().contains("unknown-record"))
    }

    @Test
    fun `should preserve remote prompts for each locale in the shared snapshot`() = runTest {
        // Given
        val store = FakeStore()
        val source = FakeSource {
            listOf(
                remote("localized", text = "Wydra", locale = "pl"),
                remote("localized", text = "Otter", hint = "River", locale = "en"),
            )
        }

        // When
        SyncedCatalogRepository(bundled, source, store, AppLocale.ENGLISH).refresh()
        val polishRestart = SyncedCatalogRepository(
            bundled,
            FakeSource { error("offline") },
            store,
            AppLocale.POLISH,
        )

        // Then
        assertEquals(listOf("animals-001", "localized"), ids(polishRestart))
        assertEquals("Wydra", polishRestart.prompts(setOf("animals")).last().text)
    }

    @Test
    fun `should preserve the Polish default for remote records without a locale`() = runTest {
        // Given
        val repository = SyncedCatalogRepository(
            bundled,
            FakeSource { listOf(remote("untagged")) },
            FakeStore(),
            AppLocale.POLISH,
        )

        // When
        repository.refresh()

        // Then
        assertEquals(listOf("animals-001", "untagged"), ids(repository))
    }

    @Test
    fun `should read legacy snapshots as Polish records`() = runTest {
        // Given
        val legacySnapshot = """
            {
              "schemaVersion": 1,
              "prompts": [
                {"id": "legacy", "categoryId": "animals", "text": "Wydra", "hint": "Rzeka"}
              ]
            }
        """.trimIndent()

        // When
        val polishRepository = SyncedCatalogRepository(
            bundled,
            FakeSource { error("offline") },
            FakeStore(legacySnapshot),
            AppLocale.POLISH,
        )
        val englishRepository = SyncedCatalogRepository(
            bundled,
            FakeSource { error("offline") },
            FakeStore(legacySnapshot),
            AppLocale.ENGLISH,
        )

        // Then
        assertEquals(listOf("animals-001", "legacy"), ids(polishRepository))
        assertEquals(listOf("animals-001"), ids(englishRepository))
    }

    @Test
    fun `should isolate market scoped records and retain both markets in the shared cache`() = runTest {
        val marketCatalog = object : CatalogRepository {
            override fun categories() = listOf(
                Category("animals", "Animals", "paw"),
                Category("actors-us", "US actors", "sparkles"),
                Category("actors-gb", "UK actors", "sparkles"),
            )

            override fun prompts(categoryIds: Set<String>) = listOf(
                Prompt("animals-001", "animals", "Otter", "River"),
                Prompt("actors-us-001", "actors-us", "US actor", "US film"),
                Prompt("actors-gb-001", "actors-gb", "UK actor", "UK film"),
            ).filter { it.categoryId in categoryIds }
        }
        val store = FakeStore()
        val source = FakeSource {
            listOf(
                remote("us-remote", category = "actors-us", text = "US remote", locale = "en", market = "us"),
                remote("gb-remote", category = "actors-gb", text = "UK remote", locale = "en", market = "gb"),
                remote("shared-remote", text = "Common", locale = "en"),
            )
        }

        val english = SyncedCatalogRepository(
            marketCatalog,
            source,
            store,
            AppLocale.ENGLISH,
        )
        english.refresh()

        assertEquals(
            setOf("us-remote", "shared-remote"),
            english.prompts(setOf("actors-us", "animals")).map { it.id }.toSet() -
                setOf("animals-001", "actors-us-001", "actors-gb-001"),
        )
        assertEquals(
            setOf("gb-remote", "shared-remote"),
            english.prompts(setOf("actors-gb", "animals")).map { it.id }.toSet() -
                setOf("animals-001", "actors-us-001", "actors-gb-001"),
        )
    }

    @Test
    fun `should prefer US specific remote content over shared content with the same id`() = runTest {
        val repository = SyncedCatalogRepository(
            bundled,
            FakeSource {
                listOf(
                    remote("same", text = "Shared", locale = "en"),
                    remote("same", text = "US version", locale = "en", market = "us"),
                )
            },
            FakeStore(),
            AppLocale.ENGLISH,
        )

        repository.refresh()

        assertEquals("US version", repository.prompts(setOf("animals")).last().text)
    }

    @Test
    fun `should map legacy Polish celebrity records without exposing them to other markets`() = runTest {
        val source = FakeSource {
            listOf(
                remote("legacy-actor", category = "polish_actors", text = "Polish actor", locale = "pl"),
                remote(
                    "wrong-market",
                    category = "polish_actors",
                    text = "Wrong market",
                    locale = "pl",
                    market = "us",
                ),
            )
        }
        val repository = SyncedCatalogRepository(
            legacyCelebrityCatalog,
            source,
            FakeStore(),
            AppLocale.POLISH,
        )

        assertTrue(repository.refresh().isSuccess)

        val migrated = repository.prompts(setOf("actors-pl"))
        assertTrue(migrated.any {
            it.id == "actors-pl-legacy-legacy-actor" &&
                it.categoryId == "actors-pl" &&
                it.text == "Polish actor"
        })
        assertTrue(migrated.none { it.text == "Wrong market" })
        assertTrue(repository.prompts(setOf("actors-us")).none { it.text == "Polish actor" })
        assertTrue(repository.prompts(setOf("polish_actors")).any { it.id == "legacy-actor" })
    }

    @Test
    fun `should upgrade v1 and v2 legacy celebrity snapshots on refresh`() = runTest {
        val snapshots = listOf(
            1 to """
                {
                  "schemaVersion": 1,
                  "prompts": [
                    {"id":"legacy-v1","categoryId":"polish_actors","text":"Polish actor","hint":"A film"}
                  ]
                }
            """.trimIndent(),
            2 to """
                {
                  "schemaVersion": 2,
                  "prompts": [
                    {"id":"legacy-v2","categoryId":"polish_actors","text":"Polish actor","hint":"A film","locale":"pl"}
                  ]
                }
            """.trimIndent(),
        )
        for ((version, snapshot) in snapshots) {
            val store = FakeStore(snapshot)
            val locale = if (version == 1) AppLocale.POLISH else AppLocale.ENGLISH
            val repository = SyncedCatalogRepository(
                legacyCelebrityCatalog,
                FakeSource { emptyList() },
                store,
                locale,
            )

            assertTrue(
                repository.prompts(setOf("actors-pl")).any { it.text == "Polish actor" },
                "schema $version migrated Polish category",
            )
            assertTrue(repository.refresh().isSuccess)

            val upgraded = Json.parseToJsonElement(requireNotNull(store.value)).jsonObject
            assertEquals(3, upgraded.getValue("schemaVersion").jsonPrimitive.content.toInt())
            val restarted = SyncedCatalogRepository(
                legacyCelebrityCatalog,
                FakeSource { error("offline") },
                store,
                locale,
            )
            assertTrue(restarted.prompts(setOf("actors-pl")).any { it.text == "Polish actor" })
            assertTrue(restarted.prompts(setOf("actors-us")).none { it.text == "Polish actor" })
        }
    }

    @Test
    fun `should retain market remote prompts for a restored duel category`() = runTest {
        val store = FakeStore()
        val source = FakeSource {
            listOf(
                remote("greek-duel", category = "actors-gr", text = "Έλληνας ηθοποιός", hint = "Σινεμά", locale = "el", market = "gr"),
            )
        }
        val repository = SyncedCatalogRepository(
            legacyCelebrityCatalog,
            source,
            store,
            AppLocale.ENGLISH,
        )

        assertTrue(repository.refresh().isSuccess)
        assertEquals(
            "Έλληνας ηθοποιός",
            repository.prompts(setOf("actors-gr")).single { it.id == "greek-duel" }.text,
        )
    }
}
