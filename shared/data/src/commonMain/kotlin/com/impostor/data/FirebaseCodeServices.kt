package com.impostor.data

import com.impostor.domain.AnalyticsEvent
import com.impostor.domain.AnalyticsService
import com.impostor.domain.RemoteCode
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.analytics.analytics
import dev.gitlive.firebase.firestore.FirebaseFirestore
import dev.gitlive.firebase.firestore.Timestamp
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.firestore.toMilliseconds
import kotlinx.serialization.Serializable

@Serializable
internal data class PromoCodeDocument(
    val enabled: Boolean = false,
    val unlockAllCategories: Boolean = false,
    val categoryIds: List<String> = emptyList(),
    val expiresAt: Timestamp? = null,
)

internal fun PromoCodeDocument.toRemoteCode(code: String): RemoteCode = RemoteCode(
    value = code,
    categoryIds = categoryIds.toSet(),
    enabled = enabled,
    unlockAllCategories = unlockAllCategories,
    expiresAtMillis = expiresAt?.toMilliseconds()?.toLong(),
)

internal class FirestoreRemoteCodeSource(
    private val firestore: FirebaseFirestore = Firebase.firestore,
) : RemoteCodeSource {
    override suspend fun fetchCodes(): List<RemoteCode>? = runCatching {
        firestore.collection("promoCodes").get().documents.mapNotNull { document ->
            if (!document.exists) return@mapNotNull null
            runCatching { document.data<PromoCodeDocument>().toRemoteCode(document.id) }.getOrNull()
        }
    }.getOrNull()
}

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
                AnalyticsEvent.CODES_OPENED -> Firebase.analytics.logEvent("codes_opened")
                AnalyticsEvent.CODE_VALIDATED -> {
                    val result = parameters["result"] ?: return@runCatching
                    Firebase.analytics.logEvent("code_validated", mapOf("result" to result))
                }
                AnalyticsEvent.PREMIUM_SCREEN_OPENED -> Firebase.analytics.logEvent("premium_screen_opened")
                AnalyticsEvent.BLACK_FRIDAY_ACCEPTED -> Firebase.analytics.logEvent("black_friday_accepted")
                AnalyticsEvent.BLACK_FRIDAY_CANCELLED -> Firebase.analytics.logEvent("black_friday_cancelled")
                AnalyticsEvent.REVIEW_PROMPT_SHOWN -> Firebase.analytics.logEvent("review_prompt_shown")
                AnalyticsEvent.REVIEW_PROMPT_RATE_CLICKED -> Firebase.analytics.logEvent("review_prompt_rate_clicked")
                AnalyticsEvent.REVIEW_PROMPT_DISMISSED -> Firebase.analytics.logEvent("review_prompt_dismissed")
                AnalyticsEvent.DUEL_PROMO_SHOWN -> Firebase.analytics.logEvent("duel_promo_shown")
                AnalyticsEvent.DUEL_PROMO_TRY_CLICKED -> Firebase.analytics.logEvent("duel_promo_try_clicked")
                AnalyticsEvent.DUEL_PROMO_DISMISSED -> Firebase.analytics.logEvent("duel_promo_dismissed")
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