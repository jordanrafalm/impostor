package com.impostor.app

/** Minimal platform key-value storage; all keys and rules live in common code. */
internal interface PreferenceStore {
    fun contains(key: String): Boolean
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun getBoolean(key: String): Boolean
    fun putBoolean(key: String, value: Boolean)
}

internal expect fun platformPreferenceStore(): PreferenceStore

internal object PreferenceKeys {
    const val SAVED_PLAYER_NAMES = "savedPlayerNames"
    const val DUEL_PROMO_SEEN = "duelPromoSeen"
    const val DUEL_PROMO_DUE = "duelPromoDueLaunch"
    const val DUEL_PROMO_LAUNCHES = "duelPromoLaunches"
    const val DUEL_FIRST_NAME = "duelFirstName"
    const val DUEL_SECOND_NAME = "duelSecondName"
    const val ONLINE_CONSENT = "onlineConsentFirebaseOpenAIv1"
    const val ONLINE_NICKNAME = "onlineNickname"
    const val ONLINE_SELECTED_CATEGORIES = "onlineSelectedCategories"
    const val ONLINE_PROMO_SEEN = "onlinePromoSeen"
    const val SELECTED_CATEGORY_IDS = "selectedCategoryIds"
    const val SELECTED_CATEGORY = "selectedCategoryId"
    const val SEX_INTRO_ELIGIBILITY = "sexCategoryIntroEligibility"
    const val SEX_INTRO_DISMISSED = "sexCategoryIntroDismissed"
    const val REVIEW_COMPLETED_GAMES = "reviewCompletedGames"
    const val REVIEW_DEFERRED_AT = "reviewDeferredAt"
    const val REVIEW_STORE_OPENED = "reviewStoreOpened"
    const val LAST_REPORTED_APP_LANGUAGE = "lastReportedAppLanguage"
    const val MONTHLY_PRICE_NOTICE_ACKNOWLEDGED = "monthlyPriceNoticeAcknowledged"
}
