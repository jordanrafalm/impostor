package com.impostor.data

/** Prompt-content source selected deterministically from the app language. */
enum class AppMarket(
    val code: String,
    val displayName: String,
    val locale: AppLocale,
    val legacyOnly: Boolean = false,
) {
    POLAND("pl", "Polska", AppLocale.POLISH),
    GREECE("gr", "Ελλάδα", AppLocale.GREEK),
    UKRAINE("ua", "Україна", AppLocale.UKRAINIAN),
    ITALY("it", "Italia", AppLocale.ITALIAN),
    ROMANIA("ro", "România", AppLocale.ROMANIAN),
    SPAIN("es", "España", AppLocale.SPANISH),
    FRANCE("fr", "France", AppLocale.FRENCH),
    GERMANY("de", "Deutschland", AppLocale.GERMAN),
    TURKEY("tr", "Türkiye", AppLocale.TURKISH),
    PORTUGAL("pt", "Portugal", AppLocale.PORTUGUESE),
    BRAZIL("br", "Brasil", AppLocale.PORTUGUESE, legacyOnly = true),
    UNITED_KINGDOM("gb", "United Kingdom", AppLocale.ENGLISH, legacyOnly = true),
    UNITED_STATES("us", "United States", AppLocale.ENGLISH),
    EGYPT("eg", "مصر", AppLocale.ARABIC),
    SAUDI_ARABIA("sa", "السعودية", AppLocale.ARABIC, legacyOnly = true);

    companion object {
        fun fromCode(code: String?): AppMarket? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
    }

    internal val catalogFileName: String
        get() = "market-prompts.json"
}

/** The app language alone selects the content country; locale regions and saved market values are ignored. */
fun marketForAppLocale(locale: AppLocale): AppMarket =
    AppMarket.entries.single { !it.legacyOnly && it.locale == locale }

internal fun actorCategoryName(locale: AppLocale): String = when (locale) {
    AppLocale.ENGLISH -> "Actors"
    AppLocale.POLISH -> "Aktorzy"
    AppLocale.UKRAINIAN -> "Актори"
    AppLocale.ARABIC -> "ممثلون"
    AppLocale.GREEK -> "Ηθοποιοί"
    AppLocale.SPANISH -> "Actores"
    AppLocale.ITALIAN -> "Attori"
    AppLocale.PORTUGUESE -> "Atores"
    AppLocale.ROMANIAN -> "Actori"
    AppLocale.FRENCH -> "Acteurs"
    AppLocale.GERMAN -> "Schauspieler"
    AppLocale.TURKISH -> "Oyuncular"
}

internal fun influencerCategoryName(locale: AppLocale): String = when (locale) {
    AppLocale.ENGLISH -> "Influencers"
    AppLocale.POLISH -> "Twórcy internetowi"
    AppLocale.UKRAINIAN -> "Блогери"
    AppLocale.ARABIC -> "صنّاع المحتوى"
    AppLocale.GREEK -> "Δημιουργοί"
    AppLocale.SPANISH -> "Influencers"
    AppLocale.ITALIAN -> "Influencer"
    AppLocale.PORTUGUESE -> "Influenciadores"
    AppLocale.ROMANIAN -> "Influenceri"
    AppLocale.FRENCH -> "Créateurs"
    AppLocale.GERMAN -> "Influencer"
    AppLocale.TURKISH -> "İçerik üreticileri"
}
