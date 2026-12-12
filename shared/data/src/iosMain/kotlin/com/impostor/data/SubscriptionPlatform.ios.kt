package com.impostor.data

import com.impostor.domain.Entitlement
import com.impostor.domain.EntitlementSource
import com.impostor.domain.MonthlyPriceNoticeEligibility
import com.impostor.domain.SubscriptionError
import com.impostor.domain.SubscriptionException
import com.impostor.domain.SubscriptionComparablePrice
import com.impostor.domain.SubscriptionProduct
import com.impostor.domain.SubscriptionPlan
import com.impostor.domain.SubscriptionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSNotification
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUUID
import kotlin.coroutines.resume

private const val REQUEST_NOTIFICATION = "com.impostor.storekit.request"
private const val RESPONSE_NOTIFICATION = "com.impostor.storekit.response"
private const val ENTITLEMENT_UPDATE_NOTIFICATION = "com.impostor.storekit.entitlementUpdate"

actual fun platformStoreBillingClient(): StoreBillingClient = IosStoreKitBillingClient()

actual fun platformEntitlementStore(): EntitlementStore = UserDefaultsEntitlementStore()

actual fun platformTrialStore(): TrialStore = UserDefaultsTrialStore()

actual fun initializePlatformStoreBilling(context: Any) = Unit

private class IosStoreKitBillingClient : StoreBillingClient {
	override suspend fun monthlyPriceNoticeEligibility(): MonthlyPriceNoticeEligibility =
		request("monthlyPriceNotice") { response ->
			Result.success(
				when (response["status"]) {
					"eligible" -> {
						val renewal = response["renewalPrice"] as? String
						val current = response["currentPrice"] as? String
						if (renewal.isNullOrBlank() || current.isNullOrBlank()) {
							MonthlyPriceNoticeEligibility.Unknown
						} else {
							MonthlyPriceNoticeEligibility.Eligible(renewal, current)
						}
					}
					"ineligible" -> MonthlyPriceNoticeEligibility.Ineligible
					else -> MonthlyPriceNoticeEligibility.Unknown
				},
			)
		}.getOrElse { MonthlyPriceNoticeEligibility.Unknown }

	override val entitlementUpdates: Flow<Entitlement>
		get() = updates
	private val updates = MutableSharedFlow<Entitlement>(extraBufferCapacity = 1)
	private val updateObserver = NSNotificationCenter.defaultCenter.addObserverForName(
		ENTITLEMENT_UPDATE_NOTIFICATION,
		null,
		null,
	) { notification ->
		val values: Map<Any?, *> = notification?.userInfo ?: return@addObserverForName
		values.toEntitlementResult(SubscriptionError.STORE_UNAVAILABLE)
			.getOrNull()
			?.let(updates::tryEmit)
	}

	override suspend fun loadProducts(): Result<List<SubscriptionProduct>> {
		val products = mutableListOf<SubscriptionProduct>()
		for (plan in SubscriptionPlan.entries) {
			val result = request("load", plan.productId) { response ->
				if (response["status"] == "success" && response["productId"] == plan.productId) {
					Result.success(
						SubscriptionProduct(
							plan = plan,
							productId = plan.productId,
							title = response["title"] as? String ?: "Impostor Premium",
							formattedPrice = response["price"] as? String ?: "",
							periodLabel = response["period"] as? String ?: "",
							comparablePrice = (response["comparisonPrice"] as? NSNumber)?.doubleValue?.let { amount ->
								(response["comparisonCurrency"] as? String)?.let { currency ->
									SubscriptionComparablePrice(amount, currency)
								}
							},
						),
					)
				} else {
					Result.failure(response.error(SubscriptionError.PRODUCT_UNAVAILABLE))
				}
			}
			result.onSuccess(products::add)
			result.onFailure {
				if ((it as? SubscriptionException)?.error != SubscriptionError.PRODUCT_UNAVAILABLE) {
					return Result.failure(it)
				}
			}
		}
		return Result.success(products)
	}

	override suspend fun purchase(plan: SubscriptionPlan): Result<Entitlement> = request("purchase", plan.productId) { response ->
		response.toEntitlementResult(SubscriptionError.PURCHASE_FAILED)
	}

	override suspend fun restorePurchases(): Result<Entitlement> = request("restore") { response ->
		response.toEntitlementResult(SubscriptionError.RESTORE_FAILED)
	}

	override suspend fun queryCurrentEntitlement(): Result<Entitlement> = request("reconcile") { response ->
		response.toEntitlementResult(SubscriptionError.STORE_UNAVAILABLE)
	}

	override suspend fun openManageSubscriptions(): Result<Unit> = request("manage") { response ->
		if (response["status"] == "success") Result.success(Unit)
		else Result.failure(response.error(SubscriptionError.STORE_UNAVAILABLE))
	}

	private suspend fun <T> request(
		action: String,
		productId: String? = null,
		map: (Map<Any?, Any?>) -> Result<T>,
	): Result<T> = suspendCancellableCoroutine { continuation ->
		val center = NSNotificationCenter.defaultCenter
		val requestId = NSUUID.UUID().UUIDString
		var observer: Any? = null
		observer = center.addObserverForName(RESPONSE_NOTIFICATION, null, null) { notification ->
			val values: Map<Any?, *> = notification?.userInfo ?: return@addObserverForName
			if (values["requestId"] != requestId || !continuation.isActive) return@addObserverForName
			observer?.let(center::removeObserver)
			continuation.resume(map(values))
		}
		val values = mutableMapOf<Any?, Any?>(
			"requestId" to requestId,
			"action" to action,
		)
		productId?.let { values["productId"] = it }
		center.postNotificationName(REQUEST_NOTIFICATION, null, values)
		continuation.invokeOnCancellation { observer?.let(center::removeObserver) }
	}
}

private class UserDefaultsEntitlementStore : EntitlementStore {
	private val defaults = NSUserDefaults.standardUserDefaults

	override fun read(): CachedEntitlement? {
		val verifiedAt = defaults.doubleForKey(KEY_LAST_VERIFIED_AT)
		if (verifiedAt <= 0.0) return null
		val expiresAt = defaults.doubleForKey(KEY_EXPIRES_AT)
		return CachedEntitlement(
			entitled = defaults.boolForKey(KEY_ENTITLED),
			expiresAtMillis = expiresAt.toLong().takeIf { it > 0L },
			lastVerifiedAtMillis = verifiedAt.toLong(),
		)
	}

	override fun write(entitlement: CachedEntitlement) {
		defaults.setBool(entitlement.entitled, forKey = KEY_ENTITLED)
		defaults.setDouble((entitlement.expiresAtMillis ?: 0L).toDouble(), forKey = KEY_EXPIRES_AT)
		defaults.setDouble(entitlement.lastVerifiedAtMillis.toDouble(), forKey = KEY_LAST_VERIFIED_AT)
	}

	private companion object {
		const val KEY_ENTITLED = "entitled"
		const val KEY_EXPIRES_AT = "expires_at_millis"
		const val KEY_LAST_VERIFIED_AT = "last_verified_at_millis"
	}
}

private class UserDefaultsTrialStore : DurableTrialStore {
	private val defaults = NSUserDefaults.standardUserDefaults

	override fun read(): CachedTrialState = defaults.stringForKey(KEY_STATE)?.let(::decodeTrialState)
		?: CachedTrialState(
			startedGames = defaults.integerForKey(KEY_COMPLETED_GAMES).toInt(),
			lastStartedSessionId = defaults.stringForKey(KEY_LAST_SESSION_ID),
		)

	override fun write(state: CachedTrialState) {
		defaults.setObject(encodeTrialState(state), forKey = KEY_STATE)
		defaults.setInteger(state.startedGames.toLong(), forKey = KEY_COMPLETED_GAMES)
		if (state.lastStartedSessionId == null) {
			defaults.removeObjectForKey(KEY_LAST_SESSION_ID)
		} else {
			defaults.setObject(state.lastStartedSessionId, forKey = KEY_LAST_SESSION_ID)
		}
	}

	override fun writeDurably(state: CachedTrialState): Boolean {
		write(state)
		return defaults.synchronize()
	}

	private companion object {
		// Keep legacy keys so an app update preserves the used trial allowance.
		const val KEY_COMPLETED_GAMES = "impostor_trial_completed_games"
		const val KEY_LAST_SESSION_ID = "impostor_trial_last_completed_session_id"
		const val KEY_STATE = "impostor_trial_state_v2"
	}
}

private fun Map<Any?, Any?>.toEntitlementResult(fallback: SubscriptionError): Result<Entitlement> =
	when (this["status"]) {
		"active" -> Result.success(
			Entitlement(
				state = SubscriptionState.ACTIVE,
				expiresAtMillis = (this["expiresAtMillis"] as? Number)?.toLong(),
				source = EntitlementSource.STORE,
			),
		)
		"locked" -> Result.success(Entitlement(state = SubscriptionState.LOCKED, source = EntitlementSource.STORE))
		"expired" -> Result.success(Entitlement(state = SubscriptionState.EXPIRED, source = EntitlementSource.STORE))
		"revoked" -> Result.success(Entitlement(state = SubscriptionState.REVOKED, source = EntitlementSource.STORE))
		else -> Result.failure(error(fallback))
	}

private fun Map<Any?, Any?>.error(default: SubscriptionError): SubscriptionException =
	SubscriptionException(
		when (this["error"]) {
			"cancelled" -> SubscriptionError.PURCHASE_CANCELLED
			"pending" -> SubscriptionError.PURCHASE_PENDING
			"unverified" -> SubscriptionError.PURCHASE_FAILED
			"unavailable" -> SubscriptionError.PRODUCT_UNAVAILABLE
			"store_unavailable" -> SubscriptionError.STORE_UNAVAILABLE
			else -> default
		},
	)

