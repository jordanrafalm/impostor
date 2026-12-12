package com.impostor.app

private const val FIRST_PROMO_LAUNCH_FOR_EXISTING = 1
private const val FIRST_PROMO_LAUNCH_FOR_FRESH = 3

/**
 * Counts this app launch and reports whether the Duel announcement is due: right away after an
 * update, or on the third launch of a fresh install. Call once per process before other preference writes.
 */
internal fun registerDuelPromoLaunch(): Boolean {
    val store = platformPreferenceStore()
    if (store.getBoolean(PreferenceKeys.DUEL_PROMO_SEEN)) return false
    val due = store.getString(PreferenceKeys.DUEL_PROMO_DUE)?.toIntOrNull() ?: run {
        val value = if (isExistingInstallation()) FIRST_PROMO_LAUNCH_FOR_EXISTING else FIRST_PROMO_LAUNCH_FOR_FRESH
        store.putString(PreferenceKeys.DUEL_PROMO_DUE, value.toString())
        value
    }
    val launches = (store.getString(PreferenceKeys.DUEL_PROMO_LAUNCHES)?.toIntOrNull() ?: 0) + 1
    store.putString(PreferenceKeys.DUEL_PROMO_LAUNCHES, launches.toString())
    return launches >= due
}

internal fun markDuelPromoSeen() {
    platformPreferenceStore().putBoolean(PreferenceKeys.DUEL_PROMO_SEEN, true)
}
