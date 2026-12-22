package com.impostor.data

import com.impostor.domain.AnalyticsEvent
import com.impostor.domain.AnalyticsService
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.analytics.analytics

internal class FirebaseAnalyticsService : AnalyticsService {
    override fun logAppLanguage(language: String): Boolean = try {
        Firebase.analytics.logEvent("app_language_selected", mapOf("app_language" to language))
        true
    } catch (error: Exception) {
        println("Cannot log app language: ${error.message}")
        false
    }

    override fun log(event: AnalyticsEvent, parameters: Map<String, String>) {
        runCatching {
            when (event) {
                AnalyticsEvent.PREMIUM_SCREEN_OPENED -> Firebase.analytics.logEvent("premium_screen_opened")
                AnalyticsEvent.BLACK_FRIDAY_ACCEPTED -> Firebase.analytics.logEvent("black_friday_accepted")
                AnalyticsEvent.BLACK_FRIDAY_CANCELLED -> Firebase.analytics.logEvent("black_friday_cancelled")
                AnalyticsEvent.REVIEW_PROMPT_SHOWN -> Firebase.analytics.logEvent("review_prompt_shown")
                AnalyticsEvent.REVIEW_PROMPT_RATE_CLICKED -> Firebase.analytics.logEvent("review_prompt_rate_clicked")
                AnalyticsEvent.REVIEW_PROMPT_DISMISSED -> Firebase.analytics.logEvent("review_prompt_dismissed")
                AnalyticsEvent.DUEL_PROMO_SHOWN -> Firebase.analytics.logEvent("duel_promo_shown")
                AnalyticsEvent.DUEL_PROMO_TRY_CLICKED -> Firebase.analytics.logEvent("duel_promo_try_clicked")
                AnalyticsEvent.DUEL_PROMO_DISMISSED -> Firebase.analytics.logEvent("duel_promo_dismissed")
                AnalyticsEvent.ONLINE_PROMO_SHOWN -> Firebase.analytics.logEvent("online_promo_shown")
                AnalyticsEvent.ONLINE_PROMO_TRY_CLICKED -> Firebase.analytics.logEvent("online_promo_try_clicked")
                AnalyticsEvent.ONLINE_PROMO_DISMISSED -> Firebase.analytics.logEvent("online_promo_dismissed")
                AnalyticsEvent.NOTIFICATION_CLICKED -> {
                    val type = parameters["notification_type"]?.takeIf {
                        it in setOf("party_reminder", "online_promo", "nye_2026")
                    } ?: "party_reminder"
                    Firebase.analytics.logEvent("notification_clicked", mapOf("notification_type" to type))
                }
                AnalyticsEvent.ONLINE_MODE_ENTERED -> {
                    val source = parameters["source"]?.takeIf {
                        it in setOf("home_tab", "promo_dialog")
                    } ?: "home_tab"
                    Firebase.analytics.logEvent("online_mode_entered", mapOf("source" to source))
                }
                AnalyticsEvent.GAME_STARTED -> {
                    val mode = parameters["mode"]?.takeIf {
                        it in setOf("classic", "duel", "online")
                    } ?: return@runCatching
                    Firebase.analytics.logEvent("game_started", mapOf("mode" to mode))
                }
                AnalyticsEvent.ONLINE_ERROR_REPORTED -> {
                    val reason = parameters["reason"]?.take(40)?.ifBlank { "unknown" } ?: "unknown"
                    Firebase.analytics.logEvent("online_error_reported", mapOf("reason" to reason))
                }
                AnalyticsEvent.SUBSCRIPTION_PRODUCT_LOADED -> {
                    val plan = safeSubscriptionPlan(parameters) ?: return@runCatching
                    Firebase.analytics.logEvent("subscription_product_loaded", mapOf("plan" to plan))
                }
                AnalyticsEvent.SUBSCRIPTION_PLAN_SELECTED -> {
                    val plan = safeSubscriptionPlan(parameters) ?: return@runCatching
                    Firebase.analytics.logEvent("subscription_plan_selected", mapOf("plan" to plan))
                }
                AnalyticsEvent.SUBSCRIPTION_PURCHASE_STARTED -> {
                    val plan = safeSubscriptionPlan(parameters) ?: return@runCatching
                    Firebase.analytics.logEvent("subscription_purchase_started", mapOf("plan" to plan))
                }
                AnalyticsEvent.SUBSCRIPTION_PURCHASE_RESULT -> {
                    val plan = safeSubscriptionPlan(parameters) ?: return@runCatching
                    Firebase.analytics.logEvent(
                        "subscription_purchase_result",
                        mapOf("plan" to plan, "result" to safeResult(parameters)),
                    )
                }
                AnalyticsEvent.SUBSCRIPTION_RESTORE_RESULT -> {
                    Firebase.analytics.logEvent("subscription_restore_result", mapOf("result" to safeResult(parameters)))
                }
                AnalyticsEvent.PREMIUM_ENTITLEMENT_CHANGED -> {
                    Firebase.analytics.logEvent("premium_entitlement_changed", mapOf("state" to safeResult(parameters)))
                }
                AnalyticsEvent.MONTHLY_PRICE_NOTICE_SHOWN -> Firebase.analytics.logEvent("monthly_price_notice_shown")
                AnalyticsEvent.MONTHLY_PRICE_NOTICE_ACKNOWLEDGED ->
                    Firebase.analytics.logEvent("monthly_price_notice_acknowledged")
                AnalyticsEvent.GAME_STARTED_CATEGORY -> {
                    val categoryId = parameters["category_id"] ?: return@runCatching
                    Firebase.analytics.logEvent("game_started_category", mapOf("category_id" to categoryId))
                }
            }
        }
    }

    private fun safeResult(parameters: Map<String, String>): String =
        parameters["result"]?.takeIf { it in setOf("success", "cancelled", "pending", "failed", "active", "none", "expired", "revoked", "locked") }
            ?: parameters["state"]?.takeIf { it in setOf("active", "expired", "revoked", "locked") }
            ?: "failed"
}

internal fun safeSubscriptionPlan(parameters: Map<String, String>): String? =
    parameters["plan"]?.takeIf { it == "monthly" || it == "yearly" }
