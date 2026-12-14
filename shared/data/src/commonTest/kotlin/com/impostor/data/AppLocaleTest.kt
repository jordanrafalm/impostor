package com.impostor.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class AppLocaleTest {
    @Test
    fun `should resolve Polish when it is the first supported language`() {
        // Given
        val preferredTags = listOf("pl-PL", "en-US")

        // When
        val locale = resolveAppLocale(preferredTags)

        // Then
        assertEquals(AppLocale.POLISH, locale)
    }

    @Test
    fun `should resolve English language regions`() {
        // Given
        val preferredTags = listOf("en-GB")

        // When
        val locale = resolveAppLocale(preferredTags)

        // Then
        assertEquals(AppLocale.ENGLISH, locale)
    }

    @Test
    fun `should choose the first supported language after unsupported preferences`() {
        // Given
        val preferredTags = listOf("ja-JP", "pl-PL", "en-US")

        // When
        val locale = resolveAppLocale(preferredTags)

        // Then
        assertEquals(AppLocale.POLISH, locale)
    }

    @Test
    fun `should fall back to English when preferences are unsupported or empty`() {
        // Given
        val unsupportedTags = listOf("ja-JP", "ko-KR")

        // When
        val unsupportedLocale = resolveAppLocale(unsupportedTags)
        val emptyLocale = resolveAppLocale(emptyList())

        // Then
        assertEquals(AppLocale.ENGLISH, unsupportedLocale)
        assertEquals(AppLocale.ENGLISH, emptyLocale)
    }

    @Test
    fun `should resolve Ukrainian before later supported languages`() {
        // Given
        val preferredTags = listOf("ja-JP", "uk-UA", "en-US")

        // When
        val locale = resolveAppLocale(preferredTags)

        // Then
        assertEquals(AppLocale.UKRAINIAN, locale)
    }

    @Test
    fun `should resolve all newly supported language tags`() {
        assertEquals(AppLocale.ARABIC, resolveAppLocale(listOf("ar-AE")))
        assertEquals(AppLocale.GREEK, resolveAppLocale(listOf("el-GR")))
        assertEquals(AppLocale.SPANISH, resolveAppLocale(listOf("es-ES")))
        assertEquals(AppLocale.ITALIAN, resolveAppLocale(listOf("it-IT")))
        assertEquals(AppLocale.PORTUGUESE, resolveAppLocale(listOf("pt-BR")))
        assertEquals(AppLocale.ROMANIAN, resolveAppLocale(listOf("ro-RO")))
        assertEquals(AppLocale.FRENCH, resolveAppLocale(listOf("fr-CA")))
        assertEquals(AppLocale.GERMAN, resolveAppLocale(listOf("DE_ch")))
        assertEquals(AppLocale.TURKISH, resolveAppLocale(listOf("tr-TR")))
    }

    @Test
    fun `market is determined only by app language and ignores locale region`() {
        assertEquals(AppMarket.POLAND, marketForAppLocale(resolveAppLocale(listOf("pl-PL"))))
        assertEquals(AppMarket.GREECE, marketForAppLocale(resolveAppLocale(listOf("el-GR"))))
        assertEquals(AppMarket.UKRAINE, marketForAppLocale(resolveAppLocale(listOf("uk-UA"))))
        assertEquals(AppMarket.ITALY, marketForAppLocale(resolveAppLocale(listOf("it-IT"))))
        assertEquals(AppMarket.ROMANIA, marketForAppLocale(resolveAppLocale(listOf("ro-RO"))))
        assertEquals(AppMarket.SPAIN, marketForAppLocale(resolveAppLocale(listOf("es-ES"))))
        assertEquals(AppMarket.UNITED_STATES, marketForAppLocale(resolveAppLocale(listOf("en-GB"))))
        assertEquals(AppMarket.UNITED_STATES, marketForAppLocale(resolveAppLocale(listOf("en-US"))))
        assertEquals(AppMarket.PORTUGAL, marketForAppLocale(resolveAppLocale(listOf("pt-BR"))))
        assertEquals(AppMarket.PORTUGAL, marketForAppLocale(resolveAppLocale(listOf("pt"))))
        assertEquals(AppMarket.EGYPT, marketForAppLocale(resolveAppLocale(listOf("ar-SA"))))
        assertEquals(AppMarket.EGYPT, marketForAppLocale(resolveAppLocale(listOf("ar"))))
        assertEquals(AppMarket.FRANCE, marketForAppLocale(resolveAppLocale(listOf("fr-CA"))))
        assertEquals(AppMarket.GERMANY, marketForAppLocale(resolveAppLocale(listOf("de-AT"))))
        assertEquals(AppMarket.TURKEY, marketForAppLocale(resolveAppLocale(listOf("tr-CY"))))
        assertEquals(AppMarket.UNITED_STATES, marketForAppLocale(resolveAppLocale(listOf("ja-JP"))))
        assertEquals(AppMarket.UNITED_STATES, marketForAppLocale(resolveAppLocale(emptyList())))
        assertTrue(AppMarket.fromCode("br")?.legacyOnly == true)
        assertEquals(null, AppMarket.fromCode("xx"))
    }
}
