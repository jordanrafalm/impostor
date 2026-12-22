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


internal sealed interface Route {
    data object Home : Route
    data object Players : Route
    data object Categories : Route
    data object Premium : Route
    data object Online : Route
    data object Duel : Route
    data class Reveal(val session: GameSession) : Route
    data class GameStart(val session: GameSession) : Route
}

internal enum class DuelDialog { STORAGE_ERROR, NO_PROMPTS, EXIT }

internal fun currentDuelDialog(
    storageError: Boolean,
    noPrompts: Boolean,
    exitRequested: Boolean,
    onDuelRoute: Boolean,
): DuelDialog? = when {
    storageError -> DuelDialog.STORAGE_ERROR
    onDuelRoute && noPrompts -> DuelDialog.NO_PROMPTS
    onDuelRoute && exitRequested -> DuelDialog.EXIT
    else -> null
}

internal fun duelCategoryUnlocked(categoryId: String, premium: Boolean, trialGranted: Boolean): Boolean =
    categoryId in com.impostor.domain.AlwaysFreeCategoryIds || premium || trialGranted

internal fun createClassicDuelSetup(
    firstName: String,
    secondName: String,
    selectedCategories: Set<String>,
    associations: Int,
    targetScore: Int = CLASSIC_DUEL_WINNING_SCORE,
): ClassicDuelSetup = ClassicDuelSetup(
    players = listOf(firstName, secondName).mapIndexed { index, name ->
        ClassicDuelPlayer("duel-$index", normalizePlayerName(name))
    },
    selectedCategoryIds = selectedCategories,
    associationsPerPlayer = associations,
    targetScore = targetScore,
)

internal fun duelPlayerName(input: String, defaultName: String): String =
    input.ifBlank { defaultName }

internal fun saveRoute(route: Route): List<String> =
        when (route) {
            Route.Home -> listOf("home")
            Route.Players -> listOf("players")
            Route.Categories -> listOf("categories")
            Route.Premium -> listOf("premium")
            Route.Online -> listOf("online")
            Route.Duel -> listOf("home")
            is Route.Reveal -> listOf("reveal") + saveGameSession(route.session)
            is Route.GameStart -> listOf("gameStart") + saveGameSession(route.session)
        }

internal fun restoreRoute(saved: List<String>): Route? =
        when (saved.firstOrNull()) {
            "home" -> Route.Home
            "online" -> Route.Online
            "players" -> Route.Players
            "categories" -> Route.Categories
            "premium" -> Route.Premium
            "reveal" -> restoreGameSession(saved.drop(1))?.let(Route::Reveal)
            "gameStart" -> restoreGameSession(saved.drop(1))?.let(Route::GameStart)
            else -> null
        }

internal val routeSaver = listSaver<Route, String>(
    save = { saveRoute(it) },
    restore = ::restoreRoute,
)

internal fun saveRouteStack(routes: List<Route>): List<String> = buildList {
    add(routes.size.toString())
    routes.forEach { route ->
        val savedRoute = saveRoute(route)
        add(savedRoute.size.toString())
        addAll(savedRoute)
    }
}

internal fun restoreRouteStack(saved: List<String>): List<Route>? {
    val routeCount = saved.firstOrNull()?.toIntOrNull()?.takeIf { it >= 0 } ?: return null
    val routes = mutableListOf<Route>()
    var offset = 1
    repeat(routeCount) {
        val routeSize = saved.getOrNull(offset++)?.toIntOrNull()?.takeIf { it > 0 } ?: return null
        if (routeSize > saved.size - offset) return null
        val end = offset + routeSize
        routes += restoreRoute(saved.subList(offset, end)) ?: return null
        offset = end
    }
    return routes.takeIf { offset == saved.size }
}

internal val routeStackSaver = listSaver<List<Route>, String>(
    save = { routes -> saveRouteStack(routes) },
    restore = { saved -> restoreRouteStack(saved) },
)

@OptIn(ExperimentalResourceApi::class)
@Composable
fun ImpostorApp(
    debugUnlockCategories: Boolean = false,
    online: com.impostor.domain.online.OnlineSessionRepository? = null,
) {
    var route by rememberSaveable(stateSaver = routeSaver) { mutableStateOf<Route>(Route.Home) }
    var routeBackStack by rememberSaveable(stateSaver = routeStackSaver) { mutableStateOf(emptyList()) }
    var homeModeOrdinal by rememberSaveable { mutableStateOf(0) }
    val homeMode = HomeMode.entries.getOrElse(homeModeOrdinal) { HomeMode.CLASSIC }
    val duelPreferences = remember { platformPreferenceStore() }
    var onlineConsent by remember { mutableStateOf(duelPreferences.getBoolean(PreferenceKeys.ONLINE_CONSENT)) }
    var showOnlinePrivacy by remember { mutableStateOf(false) }
    var onlineNickname by remember {
        mutableStateOf(duelPreferences.getString(PreferenceKeys.ONLINE_NICKNAME).orEmpty())
    }
    var onlineSelectedCategoriesRaw by rememberSaveable {
        mutableStateOf(duelPreferences.getString(PreferenceKeys.ONLINE_SELECTED_CATEGORIES).orEmpty().ifBlank { "places" })
    }
    val onlineSelectedCategories = onlineSelectedCategoriesRaw.split(",").filter { it.isNotBlank() }.toSet()
    var duelTargetScore by rememberSaveable { mutableStateOf(CLASSIC_DUEL_WINNING_SCORE) }
    val duelPromoDue = rememberSaveable { registerDuelPromoLaunch() }
    var duelPromoHandled by rememberSaveable { mutableStateOf(false) }
    var showDuelPromo by rememberSaveable { mutableStateOf(false) }
    var onlinePromoHandled by rememberSaveable { mutableStateOf(duelPreferences.getBoolean(PreferenceKeys.ONLINE_PROMO_SEEN)) }
    var showOnlinePromo by rememberSaveable { mutableStateOf(false) }
    var duelFirstName by rememberSaveable {
        mutableStateOf(duelPreferences.getString(PreferenceKeys.DUEL_FIRST_NAME).orEmpty())
    }
    var duelSecondName by rememberSaveable {
        mutableStateOf(duelPreferences.getString(PreferenceKeys.DUEL_SECOND_NAME).orEmpty())
    }
    var duelError by remember { mutableStateOf(0) }
    var duelMatch by remember { mutableStateOf<ClassicDuelMatch?>(null) }
    var duelMatchId by remember { mutableStateOf<String?>(null) }
    var duelInitiallyCovered by remember { mutableStateOf(false) }
    var duelTrialGranted by remember { mutableStateOf(false) }
    var duelCategoryPicker by remember { mutableStateOf(false) }
    var duelReady by remember { mutableStateOf(false) }
    var duelBusy by remember { mutableStateOf(false) }
    var duelStorageError by remember { mutableStateOf(false) }
    var duelNoPrompts by remember { mutableStateOf(false) }
    var duelExitDialog by remember { mutableStateOf(false) }
    var homeIntroStarted by rememberSaveable { mutableStateOf(false) }
    val animateHomeIntro = !homeIntroStarted
    SideEffect { homeIntroStarted = true }
    fun navigateTo(destination: Route) {
        if (route != destination) {
            routeBackStack = routeBackStack + route
            route = destination
        }
    }
    fun navigateBack() {
        if (duelBusy) return
        val previous = routeBackStack.lastOrNull()
        if (previous != null) {
            routeBackStack = routeBackStack.dropLast(1)
            route = previous
        } else if (route != Route.Home) {
            route = Route.Home
        }
    }
    PlatformBackHandler(enabled = route != Route.Home && route != Route.Online, onBack = {
        if (!duelBusy) {
            if (route == Route.Duel && duelCategoryPicker) duelCategoryPicker = false
            else if (route == Route.Duel) duelExitDialog = true else navigateBack()
        }
    })
    var launchSoundRequested by rememberSaveable { mutableStateOf(false) }
    val launchSoundPlayer = remember { platformLaunchSoundPlayer() }
    var holidaySequencePhase by remember { mutableStateOf(HomeHolidaySequencePhase.IDLE) }
    var showFreeLimitDialog by remember { mutableStateOf(false) }
    var showSexCategoryIntro by remember {
        val savedEligibility = readSexCategoryIntroEligibility()
        val eligibility = resolveSexCategoryIntroEligibility(
            storedEligibility = savedEligibility,
            detectedExistingInstallation = if (savedEligibility == null) isExistingInstallation() else false,
        )
        if (savedEligibility == null) writeSexCategoryIntroEligibility(eligibility)
        mutableStateOf(shouldShowSexCategoryIntro(eligibility, hasDismissedSexCategoryIntro()))
    }
    var sexIntroIsUpgradeNotice by remember { mutableStateOf(showSexCategoryIntro) }
    val reviewPreferences = remember { ReviewPromptPreferences(platformPreferenceStore()) }
    val monthlyPriceNoticePreferences = remember { MonthlyPriceNoticePreferences(platformPreferenceStore()) }
    var showReviewPrompt by rememberSaveable { mutableStateOf(false) }
    var reviewCheckedProcessId by rememberSaveable { mutableStateOf("") }
    var reviewPromptShownThisLaunch by remember { mutableStateOf(false) }
    var priceNoticeShownThisLaunch by remember { mutableStateOf(false) }
    var priceNoticeDismissedThisLaunch by remember { mutableStateOf(false) }
    var priceNoticeDeferredThisLaunch by remember { mutableStateOf(false) }
    var priceNoticeAcknowledged by remember {
        mutableStateOf(monthlyPriceNoticePreferences.hasAcknowledged())
    }
    val reviewLaunchChecked = reviewCheckedProcessId == reviewProcessId
    var reviewOpenFailed by remember { mutableStateOf(false) }
    var updateProcessId by rememberSaveable { mutableStateOf("") }
    var updatePhase by rememberSaveable { mutableStateOf("pending") }
    var updateShownThisLaunch by rememberSaveable { mutableStateOf(false) }
    var updateOpenFailed by remember { mutableStateOf(false) }
    var updateOpening by remember { mutableStateOf(false) }
    if (updateProcessId != reviewProcessId) {
        updateProcessId = reviewProcessId
        updatePhase = "pending"
        updateShownThisLaunch = false
    }
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(showReviewPrompt) {
        if (showReviewPrompt && reviewPreferences.hasOpenedStore()) showReviewPrompt = false
    }
    var players by rememberSaveable(stateSaver = playerListSaver) { mutableStateOf(loadPlayers()) }
    var selectedCategories by rememberSaveable(stateSaver = stringSetSaver) {
        mutableStateOf(readSelectedCategoryIds() ?: setOf("animals"))
    }
    val appLanguage = stringResource(Res.string.app_language_code)
    val appLocale = remember(appLanguage) { resolveAppLocale(listOf(appLanguage)) }
    val repository = remember(appLocale) { syncedCatalogRepository(appLocale) }
    var catalogRevision by remember { mutableStateOf(0) }
    LaunchedEffect(repository) {
        repository.refresh().onFailure {
            println("Prompt catalog refresh failed: ${it.message ?: "unknown error"}")
        }
        catalogRevision += 1
    }
    var impostorCount by rememberSaveable { mutableStateOf(1) }
    var hintsEnabled by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable(stateSaver = setupValidationReasonSaver) {
        mutableStateOf<SetupValidation.Reason?>(null)
    }
    val subscriptionRepository = remember { SubscriptionRepositoryImpl() }
    val trialRepository = remember { TrialRepositoryImpl() }
    val scope = rememberCoroutineScope()
    val duelCoordinator = remember(trialRepository) {
        ClassicDuelSessionCoordinator(platformDuelSnapshotStore(), trialRepository)
    }
    fun applyDuelSessionResult(result: ClassicDuelSessionResult, restored: Boolean) {
        when (result) {
            is ClassicDuelSessionResult.Available -> {
                duelMatch = ClassicDuelGame.restoreSnapshot(result.persisted.snapshot)
                duelMatchId = result.persisted.matchId
                duelTrialGranted = result.persisted.trialGranted
                duelInitiallyCovered = restored
                duelStorageError = false
                duelReady = true
                if (restored) {
                    duelExitDialog = false
                    routeBackStack = emptyList()
                    route = Route.Duel
                }
            }
            ClassicDuelSessionResult.Empty -> {
                duelMatch = null
                duelMatchId = null
                duelTrialGranted = false
                duelCategoryPicker = false
                duelStorageError = false
                duelReady = true
                if (route == Route.Duel) {
                    route = Route.Home
                    routeBackStack = emptyList()
                }
            }
            ClassicDuelSessionResult.Invalid,
            ClassicDuelSessionResult.TemporarilyUnavailable,
            ClassicDuelSessionResult.Conflict -> {
                duelStorageError = true
                duelReady = false
            }
        }
    }
    fun loadDuelSession() {
        if (duelBusy) return
        duelBusy = true
        scope.launch {
            try {
                applyDuelSessionResult(duelCoordinator.read(), restored = true)
            } finally {
                duelBusy = false
            }
        }
    }
    fun updateDuelSession(
        match: ClassicDuelMatch,
        onSuccess: () -> Unit = {},
        transition: (ClassicDuelMatch) -> ClassicDuelMatch,
    ) {
        val matchId = duelMatchId ?: return
        if (duelBusy || !duelReady) return
        val updated = transition(match)
        duelBusy = true
        scope.launch {
            try {
                val result = duelCoordinator.update(
                    matchId,
                    ClassicDuelGame.exportSnapshot(match),
                    ClassicDuelGame.exportSnapshot(updated),
                )
                applyDuelSessionResult(result, restored = false)
                if (result is ClassicDuelSessionResult.Available) onSuccess()
            } finally {
                duelBusy = false
            }
        }
    }
    fun deleteDuelSession() {
        if (duelBusy) return
        duelBusy = true
        scope.launch {
            try {
                applyDuelSessionResult(duelCoordinator.delete(), restored = false)
                if (!duelStorageError) {
                    duelExitDialog = false
                    duelNoPrompts = false
                    route = Route.Home
                    routeBackStack = emptyList()
                }
            } finally {
                duelBusy = false
            }
        }
    }
    LaunchedEffect(duelCoordinator) { loadDuelSession() }
    var startingGame by remember { mutableStateOf(false) }
    val analytics = remember { analyticsService() }
    val appLanguageStore = remember { platformPreferenceStore() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var appInForeground by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var monthlyPriceNoticeEligibility by remember {
        mutableStateOf<MonthlyPriceNoticeEligibility>(MonthlyPriceNoticeEligibility.Unknown)
    }
    var notificationPermissionPromptStatus by remember {
        mutableStateOf(NotificationPermissionPromptStatus.PENDING_CHECK)
    }
    var notificationPermissionPromptRequiredThisLaunch by remember { mutableStateOf(false) }
    LaunchedEffect(appLanguage) {
        reportAppLanguage(appLanguage, appLanguageStore, analytics)
    }
    LaunchedEffect(subscriptionRepository) {
        subscriptionRepository.reconcileEntitlement()
    }
    DisposableEffect(lifecycle, subscriptionRepository, appLanguage) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                appInForeground = true
                reportAppLanguage(appLanguage, appLanguageStore, analytics)
                scope.launch { subscriptionRepository.reconcileEntitlement() }
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                appInForeground = false
                monthlyPriceNoticeEligibility = MonthlyPriceNoticeEligibility.Unknown
                if (updatePhase == "checking" || updatePhase == "available") updatePhase = "pending"
                if (updatePhase == "shown") updatePhase = "done"
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val entitlement by subscriptionRepository.entitlement.collectAsState(
        com.impostor.domain.Entitlement(
            state = SubscriptionState.LOCKED,
            source = com.impostor.domain.EntitlementSource.LOCAL_CACHE,
        ),
    )
    val trialState by trialRepository.state.collectAsState()
    var reminderRequested by rememberSaveable { mutableStateOf(false) }
    val reviewPromptIsShown = rememberUpdatedState(showReviewPrompt)
    val reviewWasShownThisLaunch = rememberUpdatedState(reviewPromptShownThisLaunch)
    val updateWasShownThisLaunch = rememberUpdatedState(updateShownThisLaunch)
    LaunchedEffect(
        subscriptionRepository,
        appInForeground,
        priceNoticeAcknowledged,
        priceNoticeDismissedThisLaunch,
        notificationPermissionPromptRequiredThisLaunch,
        entitlement.state,
        entitlement.source,
        entitlement.expiresAtMillis,
    ) {
        monthlyPriceNoticeEligibility = MonthlyPriceNoticeEligibility.Unknown
        if (!appInForeground || priceNoticeAcknowledged || priceNoticeDismissedThisLaunch) {
            return@LaunchedEffect
        }
        val eligibility = subscriptionRepository.monthlyPriceNoticeEligibility()
        monthlyPriceNoticeEligibility = eligibility
        if (eligibility is MonthlyPriceNoticeEligibility.Eligible &&
            (reviewWasShownThisLaunch.value || reviewPromptIsShown.value || updateWasShownThisLaunch.value ||
                notificationPermissionPromptRequiredThisLaunch)
        ) {
            priceNoticeDeferredThisLaunch = true
        }
    }
    val priceNoticeMayShowThisLaunch =
        monthlyPriceNoticeEligibility is MonthlyPriceNoticeEligibility.Eligible &&
            !priceNoticeAcknowledged &&
            !priceNoticeDismissedThisLaunch &&
            !priceNoticeDeferredThisLaunch
    val showMonthlyPriceNotice = shouldShowMonthlyPriceNotice(
        eligibility = monthlyPriceNoticeEligibility,
        acknowledged = priceNoticeAcknowledged,
        dismissedThisLaunch = priceNoticeDismissedThisLaunch,
        deferredThisLaunch = priceNoticeDeferredThisLaunch,
        isHome = route == Route.Home,
        isForeground = appInForeground,
        startupPromptChecked = reviewLaunchChecked,
        hasBlockingPrompt = showSexCategoryIntro || showReviewPrompt ||
            reviewPromptShownThisLaunch || updatePhase == "shown" || updateShownThisLaunch,
        notificationPermissionPromptStatus = notificationPermissionPromptStatus,
    )
    LaunchedEffect(showMonthlyPriceNotice) {
        if (showMonthlyPriceNotice) {
            priceNoticeShownThisLaunch = true
            analytics.log(AnalyticsEvent.MONTHLY_PRICE_NOTICE_SHOWN)
        }
    }
    val categories = remember(repository) { repository.categories() }
    val compatibilityCategories = remember(repository) { repository.compatibilityCategories() }
    val sessionCategories = remember(categories, compatibilityCategories) {
        categories + compatibilityCategories
    }
    val allCategoryIds = remember(categories) { categories.map { it.id }.toSet() }
    val prompts = remember(repository, catalogRevision) {
        repository.prompts(sessionCategories.map { it.id }.toSet())
    }
    val premiumUnlocked = entitlement.unlocksAllCategories()
    val unlockedCategories = if (allCategoriesAvailable(debugUnlockCategories, trialState, entitlement)) {
        allCategoryIds
    } else {
        allCategoryIds.intersect(com.impostor.domain.AlwaysFreeCategoryIds)
    }

    LaunchedEffect(categories, selectedCategories, appLocale) {
        val normalizedSelection = normalizeAndPersistSelectedCategoryIds(
            selectedCategoryIds = selectedCategories,
            categoryIdsInCatalogOrder = categories.map { it.id },
            locale = appLocale,
            persist = ::writeSelectedCategoryIds,
        )
        if (normalizedSelection != selectedCategories) {
            selectedCategories = normalizedSelection
        }
    }

    LaunchedEffect(route, appInForeground) {
        if (updatePhase == "checking") {
            updatePhase = "pending"
        }
        if (!appInForeground || updatePhase != "pending") return@LaunchedEffect
        if (route != Route.Home || reviewLaunchChecked || reminderRequested) {
            updatePhase = "done"
            return@LaunchedEffect
        }
        updatePhase = "checking"
        val available = try {
            val result = kotlinx.coroutines.withTimeoutOrNull(3_000) { isAppUpdateAvailable() }
            if (result == null) println("App update check timed out")
            result == true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            println("App update check failed: ${error.message ?: "unknown error"}")
            false
        }
        if (updatePhase == "checking") {
            updatePhase = if (available && route == Route.Home && appInForeground) "available" else "done"
        }
    }
    LaunchedEffect(
        updatePhase, route, appInForeground, reviewLaunchChecked,
        showSexCategoryIntro, showReviewPrompt, showMonthlyPriceNotice, reminderRequested,
    ) {
        if (updatePhase == "available" && reviewLaunchChecked && mayOfferUpdate(
                isHome = route == Route.Home,
                isForeground = appInForeground,
                hasHigherPriorityPrompt = showSexCategoryIntro ||
                    showReviewPrompt || showMonthlyPriceNotice,
                notificationStarted = reminderRequested,
            )
        ) {
            updateShownThisLaunch = true
            updatePhase = "shown"
        }
    }
    LaunchedEffect(route, updatePhase, appInForeground) {
        if (appInForeground && updatePhase != "pending" && updatePhase != "checking" && !reviewLaunchChecked) {
            showReviewPrompt = route == Route.Home && reviewPreferences.shouldShowAtLaunch(
                nowMillis = currentReviewTimeMillis(),
                hasOtherStartupDialog = showSexCategoryIntro ||
                    priceNoticeMayShowThisLaunch || priceNoticeShownThisLaunch ||
                    updatePhase == "available" || updateShownThisLaunch,
            )
            reviewPromptShownThisLaunch = showReviewPrompt
            if (showReviewPrompt) analytics.log(AnalyticsEvent.REVIEW_PROMPT_SHOWN)
            reviewCheckedProcessId = reviewProcessId
        }
    }
    DisposableEffect(launchSoundPlayer) {
        onDispose { launchSoundPlayer.release() }
    }
    LaunchedEffect(Unit) {
        if (!launchSoundRequested) {
            launchSoundRequested = true
            val bytes = try {
                Res.readBytes("files/launch_sleigh_bells.mp3")
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                println("Cannot read launch audio: ${error.message}")
                null
            }
            if (bytes != null) launchSoundPlayer.play(bytes)
        }
    }
    LaunchedEffect(
        route,
        showSexCategoryIntro,
        showReviewPrompt,
        reviewLaunchChecked,
        updatePhase,
        appInForeground,
        showMonthlyPriceNotice,
    ) {
        if (route == Route.Home && !showSexCategoryIntro &&
            appInForeground && reviewLaunchChecked && !showReviewPrompt &&
            updatePhase != "available" && updatePhase != "shown" &&
            !showMonthlyPriceNotice && !reminderRequested
        ) {
            reminderRequested = true
            notificationPermissionPromptStatus = NotificationPermissionPromptStatus.PENDING_CHECK
            platformNotificationScheduler().requestPermissionAndSchedulePartyReminder { status ->
                notificationPermissionPromptStatus = status
                if (shouldDeferMonthlyPriceNoticeForNotificationPrompt(status)) {
                    notificationPermissionPromptRequiredThisLaunch = true
                    if (monthlyPriceNoticeEligibility is MonthlyPriceNoticeEligibility.Eligible) {
                        priceNoticeDeferredThisLaunch = true
                    }
                }
            }
        }
    }
    LaunchedEffect(
        route, appInForeground, reviewLaunchChecked, showSexCategoryIntro,
        showReviewPrompt, showMonthlyPriceNotice, showDuelPromo, updatePhase, duelReady,
    ) {
        val onlineReady = online != null || debugUnlockCategories
        if (onlineReady && !onlinePromoHandled && duelReady && route == Route.Home && appInForeground &&
            reviewLaunchChecked && !showSexCategoryIntro && !showReviewPrompt &&
            !showMonthlyPriceNotice && !showDuelPromo && updatePhase != "available" && updatePhase != "shown"
        ) {
            onlinePromoHandled = true
            duelPreferences.putBoolean(PreferenceKeys.ONLINE_PROMO_SEEN, true)
            showOnlinePromo = true
            analytics.log(AnalyticsEvent.ONLINE_PROMO_SHOWN)
        }
    }
    LaunchedEffect(
        route, appInForeground, reviewLaunchChecked, showSexCategoryIntro,
        showReviewPrompt, showMonthlyPriceNotice, showOnlinePromo, updatePhase, duelReady,
    ) {
        if (duelPromoDue && !duelPromoHandled && duelReady && route == Route.Home && appInForeground &&
            reviewLaunchChecked && !showSexCategoryIntro && !showReviewPrompt &&
            !showMonthlyPriceNotice && !showOnlinePromo && updatePhase != "available" && updatePhase != "shown"
        ) {
            duelPromoHandled = true
            markDuelPromoSeen()
            showDuelPromo = true
            analytics.log(AnalyticsEvent.DUEL_PROMO_SHOWN)
        }
    }
    LaunchedEffect(route, holidaySequencePhase) {
        if (route != Route.Home) {
            if (holidaySequencePhase != HomeHolidaySequencePhase.IDLE) {
                holidaySequencePhase = reduceHomeHolidaySequence(
                    holidaySequencePhase,
                    HomeHolidaySequenceEvent.INTERRUPTED,
                )
            }
            return@LaunchedEffect
        }

        when (holidaySequencePhase) {
            HomeHolidaySequencePhase.IDLE -> Unit
            HomeHolidaySequencePhase.BUTTONS_EXITING -> {
                delay(HOLIDAY_BUTTON_TRANSITION_MILLIS)
                holidaySequencePhase = reduceHomeHolidaySequence(
                    holidaySequencePhase,
                    HomeHolidaySequenceEvent.BUTTONS_EXITED,
                )
            }
            HomeHolidaySequencePhase.REINDEER -> {
                delay(HOLIDAY_REINDEER_FALLBACK_MILLIS)
                holidaySequencePhase = reduceHomeHolidaySequence(
                    holidaySequencePhase,
                    HomeHolidaySequenceEvent.REINDEER_FINISHED,
                )
            }
            HomeHolidaySequencePhase.BUTTONS_ENTERING -> {
                delay(HOLIDAY_BUTTON_TRANSITION_MILLIS + 250L)
                holidaySequencePhase = reduceHomeHolidaySequence(
                    holidaySequencePhase,
                    HomeHolidaySequenceEvent.BUTTONS_RETURNED,
                )
            }
        }
    }
    val isNewYearsEve = remember(appInForeground) { isNewYearsEve(currentLocalMoment()) }
    var manualFireworksActive by remember { mutableStateOf(false) }
    var fireworksSalvoNonce by remember { mutableStateOf(0) }
    LaunchedEffect(fireworksSalvoNonce, route) {
        if (route != Route.Home) {
            manualFireworksActive = false
            return@LaunchedEffect
        }
        if (fireworksSalvoNonce > 0) {
            manualFireworksActive = true
            delay(MANUAL_FIREWORKS_DURATION_MILLIS)
            manualFireworksActive = false
        }
    }
    Box(Modifier.fillMaxSize()) {
        IceBackdrop()
        SnowfallBackdrop()
        FireworksBackdrop(
            active = appInForeground && route == Route.Home && (isNewYearsEve || manualFireworksActive),
            salvoNonce = fireworksSalvoNonce,
        )
        Surface(
            color = Color.Transparent,
            modifier = Modifier.fillMaxSize().then(
                if (route == Route.Premium) Modifier
                else if (route == Route.Home || route == Route.Duel) Modifier.windowInsetsPadding(homeScreenWindowInsets())
                else Modifier.windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
            ),
        ) {
            AnimatedContent(route) { current ->
                when (current) {
                    Route.Home -> HomeScreen(players, impostorCount, hintsEnabled, error,
                        mode = homeMode,
                        duelTargetScore = duelTargetScore,
                        onDuelTargetDecrease = { duelTargetScore = (duelTargetScore - 1).coerceAtLeast(CLASSIC_DUEL_MIN_TARGET_SCORE) },
                        onDuelTargetIncrease = { duelTargetScore = (duelTargetScore + 1).coerceAtMost(CLASSIC_DUEL_MAX_TARGET_SCORE) },
                        onlineAvailable = online != null || debugUnlockCategories,
                        onlineNickname = onlineNickname,
                        onOnlineNickname = {
                            onlineNickname = it
                            duelPreferences.putString(PreferenceKeys.ONLINE_NICKNAME, it)
                        },
                        rankingService = online?.takeIf { onlineConsent },
                        onOnlinePrivacy = if (online != null) ({ showOnlinePrivacy = true }) else null,
                        onModeSelected = {
                            if (it == HomeMode.ONLINE && homeMode != HomeMode.ONLINE) {
                                analytics.log(AnalyticsEvent.ONLINE_MODE_ENTERED, mapOf("source" to "home_tab"))
                            }
                            homeModeOrdinal = it.ordinal
                            error = null
                            duelError = 0
                        },
                        duelFirstName = duelFirstName,
                        duelSecondName = duelSecondName,
                        onDuelFirstName = {
                            duelFirstName = it; duelError = 0
                            duelPreferences.putString(PreferenceKeys.DUEL_FIRST_NAME, it)
                        },
                        onDuelSecondName = {
                            duelSecondName = it; duelError = 0
                            duelPreferences.putString(PreferenceKeys.DUEL_SECOND_NAME, it)
                        },
                        duelError = when (duelError) {
                            1 -> stringResource(Res.string.duel_names_error)
                            2 -> stringResource(Res.string.duel_no_prompts)
                            3 -> stringResource(Res.string.home_validation_error, stringResource(Res.string.duel_setup))
                            else -> null
                        },
                        animateIntro = animateHomeIntro,
                        selectedCategorySummary = categories.filter {
                            it.id in if (homeMode == HomeMode.ONLINE) onlineSelectedCategories else selectedCategories
                        }.map { it.displayName }.takeIf { it.isNotEmpty() }?.joinToString(", "),
                        onPlayers = { navigateTo(Route.Players) }, onCategories = { navigateTo(Route.Categories) },
                        onCodes = { navigateTo(Route.Premium) }, onImpostorDecrease = {
                            error = null
                            impostorCount = (impostorCount - 1).coerceAtLeast(1)
                        }, onImpostorIncrease = {
                            error = null
                            impostorCount = (impostorCount + 1).coerceAtMost((players.size - 1).coerceAtLeast(1))
                        },
                        onHintsChanged = {
                            error = null
                            hintsEnabled = it
                        },
                        holidaySequencePhase = holidaySequencePhase,
                        onHolidayLongPress = {
                            fireworksSalvoNonce += 1
                        },
                        onReindeerAnimationFinished = {
                            holidaySequencePhase = reduceHomeHolidaySequence(
                                holidaySequencePhase,
                                HomeHolidaySequenceEvent.REINDEER_FINISHED,
                            )
                        },
                        onButtonsReturned = {
                            holidaySequencePhase = reduceHomeHolidaySequence(
                                holidaySequencePhase,
                                HomeHolidaySequenceEvent.BUTTONS_RETURNED,
                            )
                        },
                        onShowSexCategoryIntro = {
                            sexIntroIsUpgradeNotice = false
                            showSexCategoryIntro = true
                        },
                        onStart = run {
                            val firstDefault = stringResource(Res.string.default_player, 1)
                            val secondDefault = stringResource(Res.string.default_player, 2)
                            val action: () -> Unit = start@{
                            if (startingGame || duelBusy || route != Route.Home) return@start
                            if (homeMode == HomeMode.ONLINE) {
                                if (online != null && !onlineConsent) {
                                    showOnlinePrivacy = true
                                    return@start
                                }
                                val allowedOnlineIds = categories.map { it.id }.toSet() - com.impostor.domain.online.onlineExcludedCategoryIds
                                val onlineCategories = onlineSelectedCategories.filter { it in allowedOnlineIds }.toSet()
                                if (onlineCategories.isEmpty()) {
                                    navigateTo(Route.Categories)
                                    return@start
                                }
                                val onlinePaidAllowed = premiumUnlocked || online == null
                                if (!onlinePaidAllowed && !onlineCategories.all { it in com.impostor.domain.AlwaysFreeCategoryIds }) {
                                    navigateTo(Route.Premium)
                                    return@start
                                }
                                navigateTo(Route.Online)
                                return@start
                            }
                            if (selectedCategories.isEmpty()) {
                                error = null
                                navigateTo(Route.Categories)
                                return@start
                            }
                            val usesOnlyAlwaysFreeCategories =
                                selectedCategories.all { it in com.impostor.domain.AlwaysFreeCategoryIds }
                            if (!usesOnlyAlwaysFreeCategories &&
                                !allCategoriesAvailable(
                                    debugUnlockCategories,
                                    trialRepository.state.value,
                                    entitlement,
                                )
                            ) {
                                navigateTo(Route.Premium)
                                return@start
                            }
                            if (homeMode == HomeMode.DUEL) {
                                if (!duelReady) {
                                    if (!duelBusy) duelStorageError = true
                                    return@start
                                }
                                val setup = createClassicDuelSetup(
                                    duelPlayerName(duelFirstName, firstDefault),
                                    duelPlayerName(duelSecondName, secondDefault),
                                    selectedCategories,
                                    associations = 3,
                                    targetScore = duelTargetScore,
                                )
                                val setupValidation = validateClassicDuelSetup(setup)
                                val duelPrompts = prompts.mapNotNull { prompt ->
                                    sessionCategories.firstOrNull { it.id == prompt.categoryId }?.let { category ->
                                        ClassicDuelPrompt(prompt.id, prompt.categoryId, category.displayName, prompt.text)
                                    }
                                }.filter {
                                    it.categoryId in selectedCategories && it.id.isNotBlank() &&
                                        it.categoryName.isNotBlank() && it.secretWord.isNotBlank()
                                }
                                when {
                                    !selectedCategories.all { it in unlockedCategories } -> {
                                        navigateTo(Route.Premium)
                                    }
                                    setupValidation is ClassicDuelSetupValidation.Invalid -> {
                                        duelError = when (setupValidation.reason) {
                                            ClassicDuelSetupValidation.Reason.EMPTY_PLAYER_NAME,
                                            ClassicDuelSetupValidation.Reason.DUPLICATE_PLAYER_NAMES -> 1
                                            else -> 3
                                        }
                                    }
                                    duelPrompts.isEmpty() || duelPrompts.map { it.id }.toSet().size != duelPrompts.size -> duelError = 2
                                    else -> {
                                        duelError = 0
                                        val match = ClassicDuelGame.start(setup, duelPrompts, RandomSource { Random.nextInt(it) })
                                        val matchId = "${Random.nextLong()}-${Random.nextLong()}"
                                        val requiresTrial = shouldRecordCategoryTrial(
                                            debugUnlockCategories, selectedCategories, entitlement,
                                        )
                                        duelBusy = true
                                        scope.launch {
                                            try {
                                                val result = duelCoordinator.create(
                                                    matchId, ClassicDuelGame.exportSnapshot(match), requiresTrial,
                                                )
                                                applyDuelSessionResult(result, restored = false)
                                                if (result is ClassicDuelSessionResult.Available) {
                                                    analytics.log(AnalyticsEvent.GAME_STARTED, mapOf("mode" to "duel"))
                                                    navigateTo(Route.Duel)
                                                }
                                            } finally {
                                                duelBusy = false
                                            }
                                        }
                                    }
                                }
                                return@start
                            }
                            val setup = GameSetup(players, selectedCategories, impostorCount, hintsEnabled)
                            when (val validation = ValidateGameSetupUseCase().invoke(setup)) {
                                SetupValidation.Valid -> {
                                    error = null
                                    val session = StartGameUseCase(RandomSource { Random.nextInt(it) }).invoke(
                                        setup,
                                        prompts,
                                        sessionId = Random.nextLong().toString(),
                                    )
                                    startingGame = true
                                    scope.launch {
                                        try {
                                            if (shouldRecordCategoryTrial(
                                                    debugUnlockCategories,
                                                    setup.selectedCategoryIds,
                                                    entitlement,
                                                )
                                            ) {
                                                RecordStartedGameUseCase(trialRepository).invoke(session.sessionId)
                                            }
                                            navigateTo(Route.Reveal(session))
                                            analytics.log(AnalyticsEvent.GAME_STARTED, mapOf("mode" to "classic"))
                                            reportGameStartedCategories(setup.selectedCategoryIds, analytics)
                                        } finally {
                                            startingGame = false
                                        }
                                    }
                                }
                                is SetupValidation.Invalid -> error = validation.reason
                            }
                            }
                            action
                        })
                    Route.Online -> {
                        if ((online == null && !debugUnlockCategories) || (online != null && !onlineConsent)) {
                            LaunchedEffect(Unit) { navigateBack() }
                        } else {
                            val repositoryOnline = remember(online) {
                                online ?: com.impostor.data.online.Practice(prompts, categories.associate { it.id to it.displayName })
                            }
                            val allowedOnlineIds = categories.map { it.id }.toSet() - com.impostor.domain.online.onlineExcludedCategoryIds
                            OnlineScreen(
                                service = repositoryOnline,
                                nickname = onlineNickname,
                                locale = appLocale.languageTag,
                                selectedCategories = onlineSelectedCategories.filter { it in allowedOnlineIds }.toSet().ifEmpty { setOf("places") },
                                foreground = appInForeground && route == Route.Online,
                                premiumUnlocked = premiumUnlocked || online == null,
                                onGameStarted = { analytics.log(AnalyticsEvent.GAME_STARTED, mapOf("mode" to "online")) },
                                onReportError = { reason -> analytics.log(AnalyticsEvent.ONLINE_ERROR_REPORTED, mapOf("reason" to reason)) },
                                onOpenPremium = { route = Route.Premium },
                                onBack = ::navigateBack,
                            )
                        }
                    }
                    Route.Players -> PlayersScreen(players, onBack = ::navigateBack, onPlayers = {
                        error = null
                        players = it
                        savePlayers(it)
                        impostorCount = impostorCount.coerceAtMost((it.size - 1).coerceAtLeast(1))
                    })
                    Route.Categories -> {
                        val isOnlineMode = homeMode == HomeMode.ONLINE
                        val categorySource = if (isOnlineMode) categories.filter { it.id !in com.impostor.domain.online.onlineExcludedCategoryIds } else categories
                        val onlinePaidAllowed = premiumUnlocked || online == null
                        val onlineUnlocked = if (onlinePaidAllowed) categorySource.map { it.id }.toSet() else com.impostor.domain.AlwaysFreeCategoryIds
                        CategoriesScreen(
                            options = sortByPopularity(categorySource.map { it.displayName to it.id }) { it.second },
                            selected = if (isOnlineMode) onlineSelectedCategories else selectedCategories,
                            unlocked = if (isOnlineMode) onlineUnlocked else unlockedCategories,
                            trialState = if (isOnlineMode) TrialState(startedGames = com.impostor.domain.FreeTrialGamesLimit) else trialState,
                            premiumUnlocked = if (isOnlineMode) onlinePaidAllowed else (premiumUnlocked || debugUnlockCategories),
                            onBack = ::navigateBack,
                            onOpenPremium = { navigateTo(Route.Premium) },
                            onSelected = {
                                error = null
                                if (isOnlineMode) {
                                    val encoded = it.sorted().joinToString(",")
                                    onlineSelectedCategoriesRaw = encoded
                                    duelPreferences.putString(PreferenceKeys.ONLINE_SELECTED_CATEGORIES, encoded)
                                } else {
                                    selectedCategories = it
                                }
                            },
                        )
                    }
                    Route.Premium -> PremiumSubscriptionScreen(
                        repository = subscriptionRepository,
                        analytics = analytics,
                        onClose = ::navigateBack,
                    )
                    Route.Duel -> duelMatch?.let { match ->
                        val nextCategoryIds = match.nextCategoryId?.let { setOf(it) } ?: match.setup.selectedCategoryIds
                        val duelPrompts = prompts.mapNotNull { prompt ->
                            sessionCategories.firstOrNull { it.id == prompt.categoryId }?.let { category ->
                                ClassicDuelPrompt(prompt.id, prompt.categoryId, category.displayName, prompt.text)
                            }
                        }
                        val random = RandomSource { Random.nextInt(it) }
                        val usablePrompts = duelPrompts.filter {
                            it.categoryId in nextCategoryIds &&
                                it.id.isNotBlank() && it.categoryName.isNotBlank() && it.secretWord.isNotBlank()
                        }
                        val promptsAvailable = usablePrompts.isNotEmpty() &&
                            usablePrompts.map { it.id }.toSet().size == usablePrompts.size
                        Box(Modifier.fillMaxSize()) {
                        ClassicDuelScreen(
                            match = match,
                            selectedCategorySummary = (
                                sessionCategories.filter { it.id in nextCategoryIds }.map { it.displayName } +
                                    (nextCategoryIds - sessionCategories.mapTo(mutableSetOf()) { it.id }).sorted()
                                ).joinToString(", "),
                            active = appInForeground && !duelExitDialog && !duelStorageError && !duelNoPrompts,
                            initiallyCovered = duelInitiallyCovered,
                            canExit = !duelBusy,
                            onRequestExit = { if (!duelBusy) duelExitDialog = true },
                            actions = ClassicDuelActions(
                                revealRole = { seat -> updateDuelSession(match) { ClassicDuelGame.revealRoleCard(it, seat) } },
                                hideRole = { seat -> updateDuelSession(match) { ClassicDuelGame.hideRoleCard(it, seat) } },
                                completeAssociations = { updateDuelSession(match) { ClassicDuelGame.completeAssociations(it) } },
                                revealVote = { seat -> updateDuelSession(match) { ClassicDuelGame.revealPrivateVote(it, seat) } },
                                vote = { seat, vote, guess -> updateDuelSession(match) { ClassicDuelGame.submitPrivateTurn(it, seat, vote, guess) } },
                                continueDecision = { seat -> updateDuelSession(match) { ClassicDuelGame.continuePrivateDecision(it, seat) } },
                                guess = { seat, guess -> updateDuelSession(match) { ClassicDuelGame.submitGuess(it, seat, guess) } },
                                completePass = { seat -> updateDuelSession(match) { ClassicDuelGame.completePrivatePass(it, seat) } },
                                revealResults = { updateDuelSession(match) { ClassicDuelGame.finalizeTrustedRound(it) } },
                                next = {
                                    if (!nextCategoryIds.all {
                                            duelCategoryUnlocked(it, premiumUnlocked || debugUnlockCategories, duelTrialGranted)
                                        }) {
                                        navigateTo(Route.Premium)
                                    } else if (promptsAvailable) {
                                        updateDuelSession(match) { ClassicDuelGame.nextRound(it, usablePrompts, random) }
                                    } else {
                                        duelNoPrompts = true
                                    }
                                },
                                changeCategory = { if (!duelBusy) duelCategoryPicker = true },
                                rematch = rematch@{
                                    if (duelBusy || !duelReady) return@rematch
                                    if (!promptsAvailable) {
                                        duelNoPrompts = true
                                        return@rematch
                                    }
                                    if (!match.setup.selectedCategoryIds.all { it in unlockedCategories }) {
                                        navigateTo(Route.Premium)
                                        return@rematch
                                    }
                                    val previousId = duelMatchId ?: return@rematch
                                    val replacement = ClassicDuelGame.rematch(match, usablePrompts, random)
                                    val newId = "${Random.nextLong()}-${Random.nextLong()}"
                                    val requiresTrial = shouldRecordCategoryTrial(
                                        debugUnlockCategories, match.setup.selectedCategoryIds, entitlement,
                                    )
                                    duelBusy = true
                                    scope.launch {
                                        try {
                                            val result = duelCoordinator.rematch(
                                                previousId,
                                                ClassicDuelGame.exportSnapshot(match),
                                                newId,
                                                ClassicDuelGame.exportSnapshot(replacement),
                                                requiresTrial,
                                            )
                                            applyDuelSessionResult(result, restored = false)
                                        } finally {
                                            duelBusy = false
                                        }
                                    }
                                },
                                exit = ::deleteDuelSession,
                            ),
                        )
                        if (duelCategoryPicker) {
                            Box(Modifier.fillMaxSize().background(Navy).pointerInput(Unit) { detectTapGestures {} }) {
                                CategoriesScreen(
                                    options = sortByPopularity(categories.map { it.displayName to it.id }) { it.second },
                                    selected = nextCategoryIds,
                                    unlocked = allCategoryIds.filterTo(mutableSetOf()) {
                                        duelCategoryUnlocked(it, premiumUnlocked || debugUnlockCategories, duelTrialGranted)
                                    },
                                    trialState = trialState,
                                    premiumUnlocked = premiumUnlocked || debugUnlockCategories,
                                    onBack = { if (!duelBusy) duelCategoryPicker = false },
                                    onOpenPremium = { if (!duelBusy) navigateTo(Route.Premium) },
                                    onSelected = { selection ->
                                        val categoryId = selection.single()
                                        val available = duelPrompts.filter { it.categoryId == categoryId &&
                                            it.id.isNotBlank() && it.categoryName.isNotBlank() && it.secretWord.isNotBlank()
                                        }
                                        if (available.isEmpty() || available.map { it.id }.toSet().size != available.size) {
                                            duelNoPrompts = true
                                        } else {
                                            updateDuelSession(match, onSuccess = { duelCategoryPicker = false }) {
                                                ClassicDuelGame.selectNextCategory(it, categoryId)
                                            }
                                        }
                                    },
                                    singleSelection = true,
                                    selectionEnabled = !duelBusy,
                                )
                            }
                        }
                        }
                    }
                    is Route.Reveal -> RevealScreen(current.session, players) { next -> navigateTo(next) }
                    is Route.GameStart -> GameStartScreen(
                        session = current.session,
                        players = players,
                        onCompleted = {
                            reviewPreferences.recordCompletedGame()
                            route = Route.Home
                            routeBackStack = emptyList()
                        },
                    )
                }
            }
            when (currentDuelDialog(duelStorageError, duelNoPrompts, duelExitDialog, route == Route.Duel)) {
                DuelDialog.STORAGE_ERROR -> {
                    fun dismissDuelStorageError() {
                        if (duelBusy) return
                        duelStorageError = false
                        duelExitDialog = false
                        if (route == Route.Duel) {
                            route = Route.Home
                            routeBackStack = emptyList()
                        }
                    }
                    Dialog(onDismissRequest = ::dismissDuelStorageError) {
                        Column(
                            Modifier.fillMaxWidth().background(Navy, RoundedCornerShape(24.dp)).padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(stringResource(Res.string.duel_storage_error), color = Color.White)
                            FrostButton(stringResource(Res.string.duel_storage_retry), ::loadDuelSession, Modifier.fillMaxWidth(), enabled = !duelBusy)
                            FrostButton(stringResource(Res.string.duel_storage_discard), ::deleteDuelSession, Modifier.fillMaxWidth(), enabled = !duelBusy)
                            FrostButton(stringResource(Res.string.close), ::dismissDuelStorageError, Modifier.fillMaxWidth(), enabled = !duelBusy)
                        }
                    }
                }
                DuelDialog.NO_PROMPTS -> {
                    Dialog(onDismissRequest = { duelNoPrompts = false }) {
                        Column(
                            Modifier.fillMaxWidth().background(Navy, RoundedCornerShape(24.dp)).padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(stringResource(Res.string.duel_no_prompts), color = Color.White)
                            FrostButton(stringResource(Res.string.close), { duelNoPrompts = false }, Modifier.fillMaxWidth())
                        }
                    }
                }
                DuelDialog.EXIT -> {
                    Dialog(onDismissRequest = { if (!duelBusy) duelExitDialog = false }) {
                        Column(
                            Modifier.fillMaxWidth().background(Navy, RoundedCornerShape(24.dp)).padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(stringResource(Res.string.duel_leave_title), color = Color.White, fontSize = 21.sp)
                            Text(stringResource(Res.string.duel_leave_description), color = Frost)
                            FrostButton(stringResource(Res.string.duel_continue), { duelExitDialog = false }, Modifier.fillMaxWidth(), enabled = !duelBusy)
                            FrostButton(stringResource(Res.string.duel_abandon), ::deleteDuelSession, Modifier.fillMaxWidth(), enabled = !duelBusy)
                        }
                    }
                }
                null -> Unit
            }
        }
        if (appInForeground && updatePhase != "shown" && route == Route.Home && reviewLaunchChecked && showSexCategoryIntro) {
            SexCategoryIntroDialog {
                if (sexIntroIsUpgradeNotice) markSexCategoryIntroDismissed()
                sexIntroIsUpgradeNotice = false
                showSexCategoryIntro = false
            }
        } else if (showMonthlyPriceNotice) {
            when (val eligibility = monthlyPriceNoticeEligibility) {
                is MonthlyPriceNoticeEligibility.Eligible -> MonthlyPriceNoticeDialog(
                    renewalPrice = eligibility.renewalPrice,
                    currentPrice = eligibility.currentPrice,
                    onDismiss = { priceNoticeDismissedThisLaunch = true },
                    onAcknowledge = {
                        monthlyPriceNoticePreferences.acknowledge()
                        priceNoticeAcknowledged = true
                        analytics.log(AnalyticsEvent.MONTHLY_PRICE_NOTICE_ACKNOWLEDGED)
                    },
                )
                else -> Unit
            }
        } else if (appInForeground && route == Route.Home && reviewLaunchChecked && showReviewPrompt &&
            !reviewPreferences.hasOpenedStore()
        ) {
            ReviewPromptDialog(
                openFailed = reviewOpenFailed,
                onRate = {
                    val opened = try {
                        uriHandler.openUri(reviewStoreUrl())
                        true
                    } catch (error: Exception) {
                        println("Cannot open review store: ${error.message}")
                        reviewOpenFailed = true
                        false
                    }
                    if (opened) {
                        analytics.log(AnalyticsEvent.REVIEW_PROMPT_RATE_CLICKED)
                        reviewPreferences.markStoreOpened()
                        showReviewPrompt = false
                        reviewOpenFailed = false
                    }
                },
                onNotNow = {
                    analytics.log(AnalyticsEvent.REVIEW_PROMPT_DISMISSED)
                    reviewPreferences.postpone(currentReviewTimeMillis())
                    showReviewPrompt = false
                    reviewOpenFailed = false
                },
            )
        } else if (route == Route.Home && appInForeground && updatePhase == "shown") {
            UpdatePromptDialog(
                openFailed = updateOpenFailed,
                opening = updateOpening,
                onUpdate = {
                    if (!updateOpening) {
                        updateOpening = true
                        scope.launch {
                            val opened = try {
                                openAppUpdateStore()
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: Exception) {
                                println("Cannot open update store: ${error.message ?: "unknown error"}")
                                false
                            } finally {
                                updateOpening = false
                            }
                            if (opened) updatePhase = "done" else updateOpenFailed = true
                        }
                    }
                },
                onDismiss = { updatePhase = "done" },
            )
        }
        if (showOnlinePrivacy && online != null) {
            OnlinePrivacyDialog(
                service = online,
                consent = onlineConsent,
                onConsent = {
                    duelPreferences.putBoolean(PreferenceKeys.ONLINE_CONSENT, it)
                    onlineConsent = it
                },
                onDeleted = {
                    onlineNickname = ""
                    duelPreferences.putString(PreferenceKeys.ONLINE_NICKNAME, "")
                    onlineSelectedCategoriesRaw = "places"
                    duelPreferences.putString(PreferenceKeys.ONLINE_SELECTED_CATEGORIES, "places")
                },
                onDismiss = { showOnlinePrivacy = false },
            )
        }
        if (showOnlinePromo && route == Route.Home) {
            OnlinePromoDialog(
                onTry = {
                    analytics.log(AnalyticsEvent.ONLINE_PROMO_TRY_CLICKED)
                    analytics.log(AnalyticsEvent.ONLINE_MODE_ENTERED, mapOf("source" to "promo_dialog"))
                    homeModeOrdinal = HomeMode.ONLINE.ordinal
                    showOnlinePromo = false
                },
                onDismiss = {
                    analytics.log(AnalyticsEvent.ONLINE_PROMO_DISMISSED)
                    showOnlinePromo = false
                },
            )
        }
        if (showDuelPromo && route == Route.Home) {
            DuelPromoDialog(
                onTry = {
                    analytics.log(AnalyticsEvent.DUEL_PROMO_TRY_CLICKED)
                    homeModeOrdinal = HomeMode.DUEL.ordinal
                    showDuelPromo = false
                },
                onDismiss = {
                    analytics.log(AnalyticsEvent.DUEL_PROMO_DISMISSED)
                    showDuelPromo = false
                },
            )
        }
        if (route == Route.Categories && showFreeLimitDialog) {
            FreeLimitDialog { showFreeLimitDialog = false }
        }
    }
}
