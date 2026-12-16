package com.impostor.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.impostor.data.syncedCatalogRepository
 import com.impostor.data.resolveAppLocale
import com.impostor.data.analyticsService
import com.impostor.data.SubscriptionRepositoryImpl
import com.impostor.data.TrialRepositoryImpl
import com.impostor.data.ClassicDuelSessionCoordinator
import com.impostor.data.ClassicDuelSessionResult
import com.impostor.data.platformDuelSnapshotStore
import com.impostor.domain.AnalyticsEvent
import com.impostor.domain.GameSession
import com.impostor.domain.GameSetup
import com.impostor.domain.ClassicDuelGame
import com.impostor.domain.ClassicDuelMatch
import com.impostor.domain.ClassicDuelPlayer
import com.impostor.domain.ClassicDuelPrompt
import com.impostor.domain.ClassicDuelSetup
import com.impostor.domain.ClassicDuelSetupValidation
import com.impostor.domain.CLASSIC_DUEL_WINNING_SCORE
import com.impostor.domain.CLASSIC_DUEL_MIN_TARGET_SCORE
import com.impostor.domain.CLASSIC_DUEL_MAX_TARGET_SCORE
import com.impostor.domain.validateClassicDuelSetup
import com.impostor.domain.Player
import com.impostor.domain.RandomSource
import com.impostor.domain.Role
import com.impostor.domain.MonthlyPriceNoticeEligibility
import com.impostor.domain.SetupValidation
import com.impostor.domain.StartGameUseCase
import com.impostor.domain.SubscriptionError
import com.impostor.domain.SubscriptionException
import com.impostor.domain.SubscriptionPlan
import com.impostor.domain.SubscriptionRepository
import com.impostor.domain.SubscriptionState
import com.impostor.domain.PurchasePremiumUseCase
import com.impostor.domain.RestorePurchasesUseCase
import com.impostor.domain.RecordStartedGameUseCase
import com.impostor.domain.TrialState
import com.impostor.domain.ValidateGameSetupUseCase
import com.impostor.domain.unlocksAllCategories
import com.impostor.domain.revealText
import com.impostor.domain.normalizePlayerName
import kotlin.random.Random
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import org.jetbrains.compose.resources.painterResource
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.animateLottieCompositionAsState
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import io.github.alexzhirkevich.compottie.rememberLottiePainter
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import impostor.composeapp.generated.resources.*


@Composable
internal fun PremiumSubscriptionScreen(
    repository: SubscriptionRepository,
    analytics: com.impostor.domain.AnalyticsService,
    onClose: () -> Unit,
) {
    val entitlement by repository.entitlement.collectAsState(
        com.impostor.domain.Entitlement(
            state = SubscriptionState.LOCKED,
            source = com.impostor.domain.EntitlementSource.LOCAL_CACHE,
        ),
    )
    var products by remember { mutableStateOf<Map<SubscriptionPlan, com.impostor.domain.SubscriptionProduct>>(emptyMap()) }
    var selectedPlan by rememberSaveable { mutableStateOf<SubscriptionPlan?>(null) }
    var message by remember { mutableStateOf<SubscriptionError?>(null) }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val purchase = remember(repository) { PurchasePremiumUseCase(repository) }
    val restore = remember(repository) { RestorePurchasesUseCase(repository) }
    val isBusy = entitlement.state == SubscriptionState.PURCHASING ||
        entitlement.state == SubscriptionState.RESTORING
    val closeDescription = stringResource(Res.string.close)

    LaunchedEffect(repository) {
        analytics.log(AnalyticsEvent.PREMIUM_SCREEN_OPENED)
        repository.loadProducts()
            .onSuccess { loadedProducts ->
                products = loadedProducts
                    .filter { it.productId == it.plan.productId && it.formattedPrice.isNotBlank() }
                    .associateBy { it.plan }
                if (selectedPlan?.let { it in products } != true) {
                    selectedPlan = when {
                        SubscriptionPlan.YEARLY in products -> SubscriptionPlan.YEARLY
                        SubscriptionPlan.MONTHLY in products -> SubscriptionPlan.MONTHLY
                        else -> null
                    }
                }
                products.keys.forEach { plan ->
                    analytics.log(
                        AnalyticsEvent.SUBSCRIPTION_PRODUCT_LOADED,
                        mapOf("plan" to plan.name.lowercase()),
                    )
                }
            }
            .onFailure { message = subscriptionError(it) }
    }
    LaunchedEffect(entitlement.state, entitlement.source) {
        analytics.log(AnalyticsEvent.PREMIUM_ENTITLEMENT_CHANGED, mapOf("state" to entitlement.state.name.lowercase()))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                    .padding(horizontal = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.premium_title),
                        color = PremiumMagenta,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp,
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clickable(role = SemanticsRole.Button, onClick = onClose)
                            .semantics { contentDescription = closeDescription },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("×", color = Frost, fontSize = 30.sp)
                    }
                }

                Image(
                    painter = painterResource(Res.drawable.premium_crew),
                    contentDescription = stringResource(Res.string.premium_illustration),
                    modifier = Modifier.fillMaxWidth().height(238.dp).padding(top = 8.dp),
                    contentScale = ContentScale.Fit,
                )
                Text(
                    text = stringResource(Res.string.premium_unlock_headline),
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    lineHeight = 34.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    text = stringResource(Res.string.premium_benefit_description),
                    color = Frost,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 21.sp,
                    modifier = Modifier.padding(top = 8.dp, bottom = 22.dp),
                )

                Column(
                    modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SubscriptionPlan.entries.forEach { plan ->
                        PremiumPlanCard(
                            plan = plan,
                            product = products[plan],
                            selected = selectedPlan == plan,
                            savingsPercent = if (plan == SubscriptionPlan.YEARLY) {
                                com.impostor.domain.yearlySavingsPercent(
                                    products[SubscriptionPlan.MONTHLY],
                                    products[SubscriptionPlan.YEARLY],
                                )
                            } else null,
                            onSelect = {
                                selectedPlan = plan
                                analytics.log(
                                    AnalyticsEvent.SUBSCRIPTION_PLAN_SELECTED,
                                    mapOf("plan" to plan.name.lowercase()),
                                )
                            },
                        )
                    }

                    Text(
                        text = subscriptionStateLabel(entitlement.state),
                        color = if (entitlement.state == SubscriptionState.ACTIVE) PremiumGold else Frost,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    message?.let {
                        Text(text = subscriptionErrorLabel(it), color = Color(0xFFFF8A9B), fontSize = 14.sp)
                    }
                }
            }

            val selectedProduct = selectedPlan?.let(products::get)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                    )
                    .padding(horizontal = 22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.horizontalGradient(listOf(PremiumMagenta, Color(0xFF825BFF), Cyan)))
                        .border(1.dp, Color.White.copy(alpha = .45f), RoundedCornerShape(18.dp))
                        .clickable(
                            enabled = selectedProduct != null && !isBusy,
                            role = SemanticsRole.Button,
                        ) {
                            val plan = selectedPlan ?: return@clickable
                            val planName = plan.name.lowercase()
                            analytics.log(
                                AnalyticsEvent.SUBSCRIPTION_PURCHASE_STARTED,
                                mapOf("plan" to planName),
                            )
                            message = null
                            scope.launch {
                                purchase.invoke(plan)
                                    .onFailure {
                                        message = subscriptionError(it)
                                        analytics.log(
                                            AnalyticsEvent.SUBSCRIPTION_PURCHASE_RESULT,
                                            mapOf(
                                                "plan" to planName,
                                                "result" to purchaseFailureResult(it),
                                            ),
                                        )
                                    }
                                    .onSuccess {
                                        analytics.log(
                                            AnalyticsEvent.SUBSCRIPTION_PURCHASE_RESULT,
                                            mapOf(
                                                "plan" to planName,
                                                "result" to purchaseResult(it.state),
                                            ),
                                        )
                                    }
                            }
                        }
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(Res.string.subscribe),
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp,
                        textAlign = TextAlign.Center,
                    )
                }

                selectedProduct?.let { product ->
                    Text(
                        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                        text = stringResource(
                            Res.string.subscription_auto_renewal,
                            localizedPeriodLabel(product.periodLabel),
                        ),
                        color = Frost.copy(alpha = .8f),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
                Row(
                    modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.restore_purchases),
                        color = if (isBusy) Frost.copy(alpha = .55f) else Cyan,
                        fontSize = 12.sp,
                        style = TextStyle(textDecoration = TextDecoration.Underline),
                        modifier = Modifier
                            .clickable(
                                enabled = !isBusy,
                                role = SemanticsRole.Button,
                            ) {
                                message = null
                                scope.launch {
                                    restore.invoke()
                                        .onFailure {
                                            message = subscriptionError(it)
                                            analytics.log(
                                                AnalyticsEvent.SUBSCRIPTION_RESTORE_RESULT,
                                                mapOf("result" to "failed"),
                                            )
                                        }
                                        .onSuccess { restored ->
                                            analytics.log(
                                                AnalyticsEvent.SUBSCRIPTION_RESTORE_RESULT,
                                                mapOf(
                                                    "result" to if (restored.state == SubscriptionState.ACTIVE) "active" else "none",
                                                ),
                                            )
                                        }
                                }
                            }
                            .padding(vertical = 4.dp),
                    )
                    Text("  ·  ", color = Frost, fontSize = 12.sp)
                    Text(
                        text = stringResource(Res.string.manage_subscription),
                        color = Cyan,
                        fontSize = 12.sp,
                        style = TextStyle(textDecoration = TextDecoration.Underline),
                        modifier = Modifier
                            .clickable(role = SemanticsRole.Button) {
                                scope.launch {
                                    repository.openManageSubscriptions()
                                        .onFailure { message = subscriptionError(it) }
                                }
                            }
                            .padding(vertical = 4.dp),
                    )
                }
                Row(
                    modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.privacy_policy),
                        color = Cyan,
                        fontSize = 12.sp,
                        style = TextStyle(textDecoration = TextDecoration.Underline),
                        modifier = Modifier.clickable { uriHandler.openUri(PrivacyPolicyUrl) },
                    )
                    Text("  ·  ", color = Frost, fontSize = 12.sp)
                    Text(
                        text = stringResource(Res.string.terms_of_use),
                        color = Cyan,
                        fontSize = 12.sp,
                        style = TextStyle(textDecoration = TextDecoration.Underline),
                        modifier = Modifier.clickable { uriHandler.openUri(TermsOfUseUrl) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun PremiumPlanCard(
    plan: SubscriptionPlan,
    product: com.impostor.domain.SubscriptionProduct?,
    selected: Boolean,
    savingsPercent: Int?,
    onSelect: () -> Unit,
) {
    val available = product != null
    val accent = if (plan == SubscriptionPlan.YEARLY) PremiumGold else PremiumMagenta
    val planName = when (plan) {
        SubscriptionPlan.MONTHLY -> stringResource(Res.string.premium_monthly_plan)
        SubscriptionPlan.YEARLY -> stringResource(Res.string.premium_yearly_plan)
    }
    val period = when (plan) {
        SubscriptionPlan.MONTHLY -> stringResource(Res.string.premium_monthly_period)
        SubscriptionPlan.YEARLY -> stringResource(Res.string.premium_yearly_period)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) Color(0xFF20182F) else Color(0xFF111322))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else Color(0xFF33384D),
                shape = RoundedCornerShape(20.dp),
            )
            .clickable(enabled = available, role = SemanticsRole.RadioButton, onClick = onSelect)
            .semantics {
                role = SemanticsRole.RadioButton
                this.selected = selected
            }
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(50))
                .border(2.dp, if (selected) accent else Color(0xFF778094), RoundedCornerShape(50))
                .padding(5.dp)
                .background(if (selected) accent else Color.Transparent, RoundedCornerShape(50)),
        )
        Column(modifier = Modifier.weight(1f).padding(start = 13.dp)) {
            Text(
                text = planName,
                color = if (available) Color.White else Frost.copy(alpha = .55f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (available) period else stringResource(Res.string.premium_plan_unavailable),
                color = Frost.copy(alpha = if (available) .82f else .55f),
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 3.dp),
            )
            if (savingsPercent != null) {
                Text(
                    text = stringResource(Res.string.premium_yearly_savings, savingsPercent),
                    color = Color(0xFF111322),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(PremiumGold)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Text(
            text = product?.formattedPrice ?: stringResource(Res.string.subscription_unavailable),
            color = if (available) accent else Frost.copy(alpha = .5f),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
        )
    }
}

internal fun purchaseResult(state: SubscriptionState): String = when (state) {
    SubscriptionState.ACTIVE -> "success"
    SubscriptionState.PURCHASING -> "pending"
    else -> "failed"
}

internal fun purchaseFailureResult(error: Throwable): String =
    when ((error as? SubscriptionException)?.error) {
        SubscriptionError.PURCHASE_CANCELLED -> "cancelled"
        SubscriptionError.PURCHASE_PENDING -> "pending"
        else -> "failed"
    }

internal fun subscriptionError(error: Throwable): SubscriptionError =
    (error as? SubscriptionException)?.error ?: SubscriptionError.PURCHASE_FAILED

@Composable
internal fun subscriptionErrorLabel(error: SubscriptionError): String = when (error) {
    SubscriptionError.PURCHASE_PENDING -> stringResource(Res.string.purchase_pending_message)
    SubscriptionError.PURCHASE_CANCELLED -> stringResource(Res.string.purchase_cancelled_message)
    SubscriptionError.ALREADY_OWNED -> stringResource(Res.string.already_owned_message)
    SubscriptionError.NETWORK_UNAVAILABLE -> stringResource(Res.string.network_unavailable_message)
    SubscriptionError.PRODUCT_UNAVAILABLE, SubscriptionError.STORE_UNAVAILABLE ->
        stringResource(Res.string.store_unavailable_message)
    SubscriptionError.RESTORE_FAILED -> stringResource(Res.string.restore_failed_message)
    SubscriptionError.PURCHASE_FAILED -> stringResource(Res.string.purchase_failed_message)
}

@Composable
internal fun subscriptionStateLabel(state: SubscriptionState): String = when (state) {
    SubscriptionState.LOCKED -> stringResource(Res.string.subscription_locked)
    SubscriptionState.PURCHASING -> stringResource(Res.string.subscription_purchasing)
    SubscriptionState.ACTIVE -> stringResource(Res.string.subscription_active)
    SubscriptionState.EXPIRED -> stringResource(Res.string.subscription_expired)
    SubscriptionState.REVOKED -> stringResource(Res.string.subscription_revoked)
    SubscriptionState.RESTORING -> stringResource(Res.string.subscription_restoring)
    SubscriptionState.UNAVAILABLE -> stringResource(Res.string.subscription_unavailable_state)
}

@Composable
internal fun localizedPeriodLabel(period: String): String {
    val normalized = period.trim().lowercase()
    val quantity = normalized.substringBefore(' ').toIntOrNull()
    val unit = if (quantity == null) normalized else normalized.substringAfter(' ')
    return when (unit.trimEnd('s')) {
        "day" -> when {
            quantity == 1 -> stringResource(Res.string.period_day)
            quantity != null && quantity in 2..4 -> stringResource(Res.string.period_days_2_4, quantity)
            quantity != null -> stringResource(Res.string.period_days, quantity)
            normalized.endsWith('s') -> stringResource(Res.string.period_days_unit)
            else -> stringResource(Res.string.period_day)
        }
        "week" -> when {
            quantity == 1 -> stringResource(Res.string.period_week)
            quantity != null && quantity in 2..4 -> stringResource(Res.string.period_weeks_2_4, quantity)
            quantity != null -> stringResource(Res.string.period_weeks, quantity)
            normalized.endsWith('s') -> stringResource(Res.string.period_weeks_unit)
            else -> stringResource(Res.string.period_week)
        }
        "month" -> when {
            quantity == 1 -> stringResource(Res.string.period_month)
            quantity != null && quantity in 2..4 -> stringResource(Res.string.period_months_2_4, quantity)
            quantity != null -> stringResource(Res.string.period_months, quantity)
            normalized.endsWith('s') -> stringResource(Res.string.period_months_unit)
            else -> stringResource(Res.string.period_month)
        }
        "year" -> when {
            quantity == 1 -> stringResource(Res.string.period_year)
            quantity != null && quantity in 2..4 -> stringResource(Res.string.period_years_2_4, quantity)
            quantity != null -> stringResource(Res.string.period_years, quantity)
            normalized.endsWith('s') -> stringResource(Res.string.period_years_unit)
            else -> stringResource(Res.string.period_year)
        }
        else -> stringResource(Res.string.period_other)
    }
}

