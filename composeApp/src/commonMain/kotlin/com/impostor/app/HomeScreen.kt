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


@Composable
internal fun Shell(
    title: String,
    bottomContent: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().imePadding().padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(title, color = Color.White, fontSize = 28.sp, letterSpacing = 1.sp)
            content()
        }
        bottomContent?.invoke()
    }
}

@Composable
internal fun HomeModeContent(
    mode: HomeMode,
    modifier: Modifier = Modifier,
    content: @Composable (HomeMode) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    AnimatedContent(
        targetState = mode,
        modifier = modifier.clipToBounds(),
        transitionSpec = {
            val forward = targetState.ordinal > initialState.ordinal
            val direction = homeModeSlideDirection(forward, layoutDirection)
            (slideInHorizontally(tween(300)) { direction * it } + fadeIn(tween(300)))
                .togetherWith(slideOutHorizontally(tween(300)) { -direction * it } + fadeOut(tween(300)))
        },
        label = "home-mode",
    ) { currentMode -> content(currentMode) }
}

@Composable
private fun OnlineNicknameField(nickname: String, onNickname: (String) -> Unit) {
    val label = stringResource(Res.string.online_nick)
    BasicTextField(
        value = nickname,
        onValueChange = { raw -> onNickname(raw.filter { c -> c.isLetterOrDigit() || c == ' ' }.take(18)) },
        textStyle = TextStyle(color = Color.White, fontSize = 18.sp, textAlign = TextAlign.Center),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).frostSettingBackground()
            .semantics { contentDescription = label }
            .padding(horizontal = 16.dp),
        decorationBox = { field ->
            Box(Modifier.fillMaxWidth().heightIn(min = 72.dp), contentAlignment = Alignment.Center) {
                if (nickname.isEmpty()) Text(label, color = Color(0xFFBDDAF1), fontSize = 18.sp)
                field()
            }
        },
    )
}

@Composable
private fun OnlineModeSummary(
    service: com.impostor.domain.online.OnlineSessionRepository?,
    onPrivacy: (() -> Unit)?,
) {
    Column(
        Modifier.fillMaxWidth().frostSettingBackground().padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (service == null) {
            Text(stringResource(Res.string.online_pitch), color = Cyan, fontSize = 14.sp, textAlign = TextAlign.Center)
            if (onPrivacy == null) Text(stringResource(Res.string.online_demo), color = Frost, fontSize = 13.sp, textAlign = TextAlign.Center)
        } else {
            OnlineRankings(service)
        }
        if (onPrivacy != null) {
            androidx.compose.material3.TextButton(onClick = onPrivacy) {
                Text(stringResource(Res.string.online_privacy_title), color = Cyan, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable internal fun HomeScreen(
    players: List<Player>,
    impostorCount: Int,
    hintsEnabled: Boolean,
    error: SetupValidation.Reason?,
    mode: HomeMode,
    duelTargetScore: Int,
    onDuelTargetDecrease: () -> Unit,
    onDuelTargetIncrease: () -> Unit,
    onModeSelected: (HomeMode) -> Unit,
    onlineAvailable: Boolean,
    onlineNickname: String,
    onOnlineNickname: (String) -> Unit,
    rankingService: com.impostor.domain.online.OnlineSessionRepository?,
    onOnlinePrivacy: (() -> Unit)?,
    duelFirstName: String,
    duelSecondName: String,
    onDuelFirstName: (String) -> Unit,
    onDuelSecondName: (String) -> Unit,
    duelError: String?,
    animateIntro: Boolean,
    selectedCategorySummary: String?,
    holidaySequencePhase: HomeHolidaySequencePhase,
    onPlayers: () -> Unit,
    onCategories: () -> Unit,
    onCodes: () -> Unit,
    onImpostorDecrease: () -> Unit,
    onImpostorIncrease: () -> Unit,
    onHintsChanged: (Boolean) -> Unit,
    onHolidayLongPress: () -> Unit,
    onReindeerAnimationFinished: () -> Unit,
    onButtonsReturned: () -> Unit,
    onShowSexCategoryIntro: () -> Unit,
    onStart: () -> Unit,
): Unit {
    var showRules by remember { mutableStateOf(false) }
    val buttonOffset = remember { Animatable(0f) }
    val currentOnButtonsReturned by rememberUpdatedState(onButtonsReturned)
    val currentOnReindeerAnimationFinished by rememberUpdatedState(onReindeerAnimationFinished)
    val density = LocalDensity.current

    LaunchedEffect(holidaySequencePhase) {
        when (holidaySequencePhase) {
            HomeHolidaySequencePhase.IDLE -> buttonOffset.snapTo(0f)
            HomeHolidaySequencePhase.BUTTONS_EXITING -> {
                buttonOffset.animateTo(
                    1f,
                    tween(HOLIDAY_BUTTON_TRANSITION_MILLIS.toInt(), easing = FastOutSlowInEasing),
                )
            }
            HomeHolidaySequencePhase.REINDEER -> buttonOffset.snapTo(1f)
            HomeHolidaySequencePhase.BUTTONS_ENTERING -> {
                buttonOffset.snapTo(-1f)
                buttonOffset.animateTo(
                    0f,
                    tween(HOLIDAY_BUTTON_TRANSITION_MILLIS.toInt(), easing = FastOutSlowInEasing),
                )
                currentOnButtonsReturned()
            }
        }
    }

    val swipeThreshold = with(LocalDensity.current) { 64.dp.toPx() }
    val swipeLayoutDirection = LocalLayoutDirection.current
    val currentMode by rememberUpdatedState(mode)
    val currentOnModeSelected by rememberUpdatedState(onModeSelected)
    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(swipeThreshold, swipeLayoutDirection) {
            var drag = 0f
            detectHorizontalDragGestures(
                onDragStart = { drag = 0f },
                onHorizontalDrag = { _, amount -> drag += amount },
                onDragEnd = {
                    val next = homeModeAfterSwipe(currentMode, drag, swipeThreshold, swipeLayoutDirection, onlineAvailable)
                    if (next != currentMode) currentOnModeSelected(next)
                },
            )
        },
    ) {
        val compactLayout = maxHeight < 740.dp
        val verticalPadding = if (compactLayout) 8.dp else 20.dp
        val snowmanLaneHeight = if (compactLayout) 40.dp else 52.dp
        val settingsDownshift = 88.dp / 3
        val screenWidth = maxWidth
        val screenWidthPx = with(density) { maxWidth.toPx() }
        if (hasTwoPanes(maxWidth.value, minPaneWidth = 280f, horizontalGaps = 72f)) {
            Row(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column(
                    Modifier.weight(1f).padding(top = 56.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HomeReveal(index = 0, height = 20.dp, animateIntro = animateIntro) {
                        Text(stringResource(Res.string.home_tagline), color = Frost.copy(alpha = .78f),
                            fontSize = 11.sp, letterSpacing = 5.sp, textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(8.dp))
                    HomeReveal(index = 1, height = 1.dp, animateIntro = animateIntro) {
                        LongPressLogo(onLongPress = onHolidayLongPress, onTripleTap = onShowSexCategoryIntro)
                    }
                    Spacer(Modifier.height(12.dp))
                    HomeModeSelector(mode, onModeSelected, onlineAvailable)
                    Spacer(Modifier.height(10.dp))
                    val playingNow = remember { playersOnline(currentLocalMoment()) }
                    HomeReveal(index = 2, height = 20.dp, animateIntro = animateIntro) {
                        Text("${stringResource(Res.string.home_playing_now)}: $playingNow",
                            color = Cyan, fontSize = 13.sp, letterSpacing = 2.sp)
                    }
                    HomeReveal(index = 3, height = 1.dp, animateIntro = animateIntro) {
                        Box(
                            Modifier.fullWidthHolidayLane(screenWidth, 24.dp)
                                .fillMaxWidth().aspectRatio(1125f / 647f),
                        ) {
                            HolidayLottie(
                                assetName = "christmas_sleigh.json",
                                modifier = Modifier.fillMaxSize(),
                                iterations = Int.MAX_VALUE,
                                contentScale = ContentScale.Fit,
                            )
                        }
                    }
                }
                Column(
                    Modifier.weight(1f).padding(top = 56.dp + settingsDownshift)
                        .graphicsLayer { translationX = buttonOffset.value * screenWidthPx },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HomeModeContent(mode, Modifier.fillMaxWidth()) { activeMode ->
                        HomeReveal(index = 4, height = 72.dp, animateIntro = animateIntro) {
                            when (activeMode) {
                                HomeMode.DUEL -> DuelPlayerFields(duelFirstName, duelSecondName, onDuelFirstName, onDuelSecondName)
                                HomeMode.ONLINE -> OnlineNicknameField(onlineNickname, onOnlineNickname)
                                HomeMode.CLASSIC -> FrostSettingButton(stringResource(Res.string.home_players), players.size.toString(),
                                    onPlayers, autoPulse = true, pulseDelayMillis = 0L)
                            }
                        }
                    }
                    HomeReveal(index = 5, height = 72.dp, animateIntro = animateIntro) {
                        FrostSettingButton(stringResource(Res.string.home_categories), "→", onCategories,
                            autoPulse = true, pulseDelayMillis = 600L,
                            subtitle = selectedCategorySummary?.let {
                                stringResource(Res.string.home_selected_category, it)
                            })
                    }
                    HomeModeContent(mode, Modifier.fillMaxWidth()) { activeMode ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            when (activeMode) {
                                HomeMode.DUEL -> {
                                    FrostCountSetting(stringResource(Res.string.duel_target), duelTargetScore, onDuelTargetDecrease, onDuelTargetIncrease)
                                    if (duelError != null) {
                                        Text(duelError, color = Color(0xFFFFA5B3), fontSize = 13.sp)
                                    }
                                }
                                HomeMode.ONLINE -> OnlineModeSummary(rankingService, onOnlinePrivacy)
                                HomeMode.CLASSIC -> {
                                    HomeReveal(index = 6, height = 72.dp, animateIntro = animateIntro) {
                                        FrostToggleSetting(stringResource(Res.string.home_hint), hintsEnabled, onHintsChanged)
                                    }
                                    HomeReveal(index = 7, height = 72.dp, animateIntro = animateIntro) {
                                        FrostImpostorSetting(impostorCount, onImpostorDecrease, onImpostorIncrease)
                                    }
                                }
                            }
                        }
                    }
                    error?.let { reason ->
                        val reasonLabel = when (reason) {
                            SetupValidation.Reason.TOO_FEW_PLAYERS -> stringResource(Res.string.validation_too_few_players)
                            SetupValidation.Reason.NO_CATEGORY -> stringResource(Res.string.validation_no_category)
                            SetupValidation.Reason.INVALID_IMPOSTOR_COUNT -> stringResource(Res.string.validation_invalid_impostor_count)
                            SetupValidation.Reason.DUPLICATE_PLAYER_IDS -> stringResource(Res.string.validation_duplicate_player_ids)
                            SetupValidation.Reason.DUPLICATE_PLAYER_NAMES -> stringResource(Res.string.validation_duplicate_player_names)
                            SetupValidation.Reason.EMPTY_PLAYER_NAME -> stringResource(Res.string.validation_empty_player_name)
                        }
                        HomeReveal(index = 8, height = 24.dp, animateIntro = animateIntro) {
                            Text(stringResource(Res.string.home_validation_error, reasonLabel),
                                color = Color(0xFFFFA5B3), fontSize = 13.sp)
                        }
                    }
                    Box {
                        HomeReveal(index = 10, height = 56.dp, animateIntro = animateIntro) {
                            FrostButton(stringResource(Res.string.play), onStart, Modifier.fillMaxWidth(),
                                style = FrostButtonStyle.Primary, autoPulse = true, pulseDelayMillis = 1200L)
                        }
                        // Overlay above the button so the lane takes no layout space.
                        HomeReveal(
                            index = 9, height = snowmanLaneHeight, animateIntro = animateIntro,
                            modifier = Modifier.offset(y = -snowmanLaneHeight),
                        ) {
                            SnowmanLane(
                                height = snowmanLaneHeight,
                                modifier = Modifier.fullWidthHolidayLane(screenWidth, screenWidth / 2 + 12.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    HomeReveal(index = 11, height = 56.dp, animateIntro = animateIntro) {
                        FrostButton(stringResource(Res.string.unlock_full_version), onCodes, Modifier.fillMaxWidth(),
                            style = FrostButtonStyle.Subtle, autoPulse = true, pulseDelayMillis = 1800L)
                    }
                    Spacer(Modifier.height(16.dp))
                    val uriHandler = LocalUriHandler.current
                    val creatorLinkInteractionSource = remember { MutableInteractionSource() }
                    val isCreatorLinkHovered by creatorLinkInteractionSource.collectIsHoveredAsState()
                    HomeReveal(index = 12, height = 16.dp, animateIntro = animateIntro) {
                        Text(
                            "Made by CodeWithHoney",
                            color = Frost.copy(alpha = if (isCreatorLinkHovered) .78f else .56f),
                            fontSize = 10.sp,
                            letterSpacing = 1.sp,
                            modifier = Modifier
                                .clickable(interactionSource = creatorLinkInteractionSource, indication = null) {
                                    uriHandler.openUri("https://www.codewithhoney.pl")
                                },
                        )
                    }
                    HomeReveal(index = 13, height = 14.dp, animateIntro = animateIntro) {
                        Text(
                            "v${appVersion()}",
                            color = Frost.copy(alpha = .42f),
                            fontSize = 9.sp,
                            letterSpacing = 0.5.sp,
                        )
                    }
                }
            }
        } else Column(
            modifier = Modifier.fillMaxSize()
                .imePadding()
                .padding(
                    top = verticalPadding,
                    bottom = homeScreenBottomPadding(verticalPadding),
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HomeReveal(index = 0, height = 20.dp, animateIntro = animateIntro) {
                    Text(stringResource(Res.string.home_tagline), color = Frost.copy(alpha = .78f), fontSize = 11.sp, letterSpacing = 5.sp)
                }
                Spacer(Modifier.height(8.dp))
                HomeReveal(index = 1, height = 1.dp, animateIntro = animateIntro) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LongPressLogo(
                            onLongPress = onHolidayLongPress,
                            onTripleTap = onShowSexCategoryIntro,
                        )
                        Spacer(Modifier.height(2.dp))
                        Box(
                            Modifier.width(120.dp).height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, Cyan.copy(alpha = .8f), Color.Transparent),
                                    ),
                                ),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                HomeModeSelector(mode, onModeSelected, onlineAvailable, Modifier.padding(horizontal = 24.dp))
                Spacer(Modifier.height(10.dp))
                val playingNow = remember { playersOnline(currentLocalMoment()) }
                HomeReveal(index = 2, height = 20.dp, animateIntro = animateIntro) {
                    Text(
                        "${stringResource(Res.string.home_playing_now)}: $playingNow",
                        color = Cyan,
                        fontSize = 13.sp,
                        letterSpacing = 2.sp,
                    )
                }
                HomeReveal(index = 3, height = 1.dp, animateIntro = animateIntro) {
                    Box(
                        Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            // The sleigh artwork only fills the top of its canvas; drop the empty lower part.
                            val height = (placeable.height * 3 / 10)
                                .coerceIn(constraints.minHeight, constraints.maxHeight)
                            layout(placeable.width, height) { placeable.placeRelative(0, 0) }
                        }.fillMaxWidth().aspectRatio(1125f / 647f),
                    ) {
                        HolidayLottie(
                            assetName = "christmas_sleigh.json",
                            modifier = Modifier.align(Alignment.TopCenter).fillMaxSize(),
                            iterations = Int.MAX_VALUE,
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
                Spacer(Modifier.height(settingsDownshift))
                Column(
                    Modifier.fillMaxWidth().graphicsLayer {
                        translationX = buttonOffset.value * screenWidthPx
                    },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Only the mode-specific controls slide; shared buttons stay in place.
                    HomeModeContent(mode, Modifier.fillMaxWidth()) { activeMode ->
                        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                            HomeReveal(index = 4, height = 72.dp, animateIntro = animateIntro) {
                                when (activeMode) {
                                    HomeMode.DUEL -> DuelPlayerFields(duelFirstName, duelSecondName, onDuelFirstName, onDuelSecondName)
                                    HomeMode.ONLINE -> OnlineNicknameField(onlineNickname, onOnlineNickname)
                                    HomeMode.CLASSIC -> FrostSettingButton(
                                        stringResource(Res.string.home_players),
                                        players.size.toString(),
                                        onPlayers,
                                        autoPulse = true,
                                        pulseDelayMillis = 0L,
                                    )
                                }
                            }
                        }
                    }
                    HomeReveal(index = 5, height = 72.dp, animateIntro = animateIntro,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                        FrostSettingButton(
                            stringResource(Res.string.home_categories),
                            "→",
                            onCategories,
                            autoPulse = true,
                            pulseDelayMillis = 600L,
                            subtitle = selectedCategorySummary?.let {
                                stringResource(Res.string.home_selected_category, it)
                            },
                        )
                    }
                    HomeModeContent(mode, Modifier.fillMaxWidth()) { activeMode ->
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            when (activeMode) {
                                HomeMode.DUEL -> {
                                    FrostCountSetting(stringResource(Res.string.duel_target), duelTargetScore, onDuelTargetDecrease, onDuelTargetIncrease)
                                    if (duelError != null) {
                                        Text(duelError, color = Color(0xFFFFA5B3), fontSize = 13.sp)
                                    }
                                }
                                HomeMode.ONLINE -> OnlineModeSummary(rankingService, onOnlinePrivacy)
                                HomeMode.CLASSIC -> {
                                    HomeReveal(index = 6, height = 72.dp, animateIntro = animateIntro) {
                                        FrostToggleSetting(stringResource(Res.string.home_hint), hintsEnabled, onHintsChanged)
                                    }
                                    HomeReveal(index = 7, height = 72.dp, animateIntro = animateIntro) {
                                        FrostImpostorSetting(impostorCount, onImpostorDecrease, onImpostorIncrease)
                                    }
                                }
                            }
                        }
                    }
                    val validationMessage = error?.let { reason ->
                        val reasonLabel = when (reason) {
                            SetupValidation.Reason.TOO_FEW_PLAYERS -> stringResource(Res.string.validation_too_few_players)
                            SetupValidation.Reason.NO_CATEGORY -> stringResource(Res.string.validation_no_category)
                            SetupValidation.Reason.INVALID_IMPOSTOR_COUNT -> stringResource(Res.string.validation_invalid_impostor_count)
                            SetupValidation.Reason.DUPLICATE_PLAYER_IDS -> stringResource(Res.string.validation_duplicate_player_ids)
                            SetupValidation.Reason.DUPLICATE_PLAYER_NAMES -> stringResource(Res.string.validation_duplicate_player_names)
                            SetupValidation.Reason.EMPTY_PLAYER_NAME -> stringResource(Res.string.validation_empty_player_name)
                        }
                        stringResource(Res.string.home_validation_error, reasonLabel)
                    }
                    if (validationMessage != null) {
                        HomeReveal(index = 8, height = 24.dp, animateIntro = animateIntro,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                            Text(
                                validationMessage,
                                color = Color(0xFFFFA5B3),
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().graphicsLayer {
                    translationX = buttonOffset.value * screenWidthPx
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box {
                    HomeReveal(index = 10, height = 56.dp, animateIntro = animateIntro) {
                        FrostButton(
                            text = stringResource(Res.string.play),
                            onClick = onStart,
                            style = FrostButtonStyle.Primary,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                            autoPulse = true,
                            pulseDelayMillis = 1200L,
                        )
                    }
                    // Overlay above the button so the lane takes no layout space.
                    HomeReveal(
                        index = 9, height = snowmanLaneHeight, animateIntro = animateIntro,
                        modifier = Modifier.offset(y = -snowmanLaneHeight),
                    ) {
                        SnowmanLane(height = snowmanLaneHeight)
                    }
                }
                Spacer(Modifier.height(18.dp))
                HomeReveal(index = 11, height = 56.dp, animateIntro = animateIntro) {
                    FrostButton(
                        text = stringResource(Res.string.unlock_full_version),
                        onClick = onCodes,
                        style = FrostButtonStyle.Subtle,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        autoPulse = true,
                        pulseDelayMillis = 1800L,
                    )
                }
                Spacer(Modifier.height(16.dp))
                val uriHandler = LocalUriHandler.current
                val creatorLinkInteractionSource = remember { MutableInteractionSource() }
                val isCreatorLinkHovered by creatorLinkInteractionSource.collectIsHoveredAsState()
                HomeReveal(index = 12, height = 16.dp, animateIntro = animateIntro) {
                    Text(
                        "Made by CodeWithHoney",
                        color = Frost.copy(alpha = if (isCreatorLinkHovered) .78f else .56f),
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clickable(interactionSource = creatorLinkInteractionSource, indication = null) {
                                uriHandler.openUri("https://www.codewithhoney.pl")
                            },
                    )
                }
                HomeReveal(index = 13, height = 14.dp, animateIntro = animateIntro) {
                    Text(
                        "v${appVersion()}",
                        color = Frost.copy(alpha = .42f),
                        fontSize = 9.sp,
                        letterSpacing = 0.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        HomeReveal(
            index = 0,
            height = 52.dp,
            animateIntro = animateIntro,
            modifier = Modifier.align(Alignment.TopStart).padding(20.dp).size(52.dp),
        ) {
            FrostButton(
                text = "?",
                onClick = { showRules = true },
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    translationX = buttonOffset.value * screenWidthPx
                },
                closeButton = true,
            )
        }
        if (showRules) {
            GameRulesOverlay(mode = mode, onDismiss = { showRules = false })
        }
        if (holidaySequencePhase == HomeHolidaySequencePhase.REINDEER) {
            HolidayLottie(
                assetName = "reindeer.json",
                modifier = Modifier.align(Alignment.Center).size(if (compactLayout) 220.dp else 280.dp),
                contentScale = ContentScale.Fit,
                onFinished = currentOnReindeerAnimationFinished,
            )
        }
    }
}


@Composable
internal fun LongPressLogo(
    onLongPress: () -> Unit,
    onTripleTap: () -> Unit,
) {
    var isHolding by remember { mutableStateOf(false) }
    var tapCount by remember { mutableStateOf(0) }
    var lastTapMark by remember { mutableStateOf<TimeMark?>(null) }
    val currentOnTripleTap by rememberUpdatedState(onTripleTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val haptic = LocalHapticFeedback.current
    val progress by animateFloatAsState(
        targetValue = if (isHolding) 1f else 0f,
        animationSpec = tween(if (isHolding) 1000 else 120),
        label = "holiday-sequence-long-press-progress",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown()
                isHolding = true
                val completedTap = withTimeoutOrNull(1000) {
                    waitForUpOrCancellation() != null
                } == true
                isHolding = false
                if (completedTap) {
                    val previous = lastTapMark
                    tapCount = if (previous != null && previous.elapsedNow() < 650.milliseconds) tapCount + 1 else 1
                    lastTapMark = TimeSource.Monotonic.markNow()
                    if (tapCount == 3) {
                        tapCount = 0
                        lastTapMark = null
                        currentOnTripleTap()
                    }
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    currentOnLongPress()
                    waitForUpOrCancellation()
                }
            }
        },
    ) {
        Text("IMPOSTOR", color = Color(0xFFEAF7FF), fontSize = 44.sp, letterSpacing = 1.sp)
        Box(
            Modifier.padding(top = 4.dp).width(96.dp).height(2.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Cyan.copy(alpha = .16f)),
        ) {
            Box(
                Modifier.fillMaxWidth(progress).fillMaxSize()
                    .background(Cyan.copy(alpha = .8f)),
            )
        }
    }
}

@OptIn(ExperimentalResourceApi::class)
@Composable
internal fun HolidayLottie(
    assetName: String,
    modifier: Modifier,
    iterations: Int = 1,
    contentScale: ContentScale = ContentScale.Fit,
    onFinished: (() -> Unit)? = null,
) {
    val compositionResult = rememberLottieComposition {
        LottieCompositionSpec.JsonString(Res.readBytes("files/$assetName").decodeToString())
    }
    val composition by compositionResult
    val progress by animateLottieCompositionAsState(composition, iterations = iterations)

    LaunchedEffect(compositionResult.isFailure, composition, progress) {
        if (compositionResult.isFailure || (iterations == 1 && composition != null && progress >= .999f)) {
            onFinished?.invoke()
        }
    }

    Box(modifier, contentAlignment = Alignment.Center) {
        if (composition != null) {
            Image(
                painter = rememberLottiePainter(composition = composition, progress = { progress }),
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
                contentDescription = null,
            )
        }
    }
}

@Composable
internal fun SnowmanLane(height: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "snowman-crossing")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24_000, easing = LinearEasing),
        ),
        label = "snowman-position",
    )
    val animationSize = if (height < 44.dp) 36.dp else 46.dp
    val alpha = when {
        progress < .08f -> progress / .08f
        progress > .92f -> (1f - progress) / .08f
        else -> 1f
    }

    BoxWithConstraints(modifier.fillMaxWidth().height(height).clipToBounds()) {
        HolidayLottie(
            assetName = "snowman_dance_and_sing.json",
            modifier = Modifier
                .offset(x = -animationSize + (maxWidth + animationSize) * progress)
                .size(animationSize)
                .graphicsLayer { this.alpha = alpha },
            iterations = Int.MAX_VALUE,
            contentScale = ContentScale.Fit,
        )
    }
}

internal fun Modifier.fullWidthHolidayLane(
    screenWidth: androidx.compose.ui.unit.Dp,
    startInset: androidx.compose.ui.unit.Dp,
): Modifier = layout { measurable, constraints ->
    val width = screenWidth.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(placeable.width.coerceIn(constraints.minWidth, constraints.maxWidth), placeable.height) {
        placeable.placeRelative(-startInset.roundToPx(), 0)
    }
}

@OptIn(ExperimentalResourceApi::class)
@Composable
internal fun WalkingLadyOverlay(onDismiss: () -> Unit) {
    val compositionResult = rememberLottieComposition {
        LottieCompositionSpec.JsonString(Res.readBytes("files/walking_lady.json").decodeToString())
    }
    val composition by compositionResult
    val progress by animateLottieCompositionAsState(composition, iterations = 1)

    LaunchedEffect(compositionResult.isFailure, composition, progress) {
        if (compositionResult.isFailure || (composition != null && progress >= .999f)) onDismiss()
    }

    Box(
        Modifier.fillMaxSize()
            .background(Ink.copy(alpha = .58f))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    waitForUpOrCancellation()
                    onDismiss()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (composition != null) {
            Image(
                painter = rememberLottiePainter(composition = composition, progress = { progress }),
                contentDescription = stringResource(Res.string.walking_lady_animation),
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(280.dp),
            )
        }
    }
}

@Composable
internal fun HomeReveal(
    index: Int,
    height: androidx.compose.ui.unit.Dp,
    animateIntro: Boolean,
    modifier: Modifier = Modifier.fillMaxWidth(),
    content: @Composable () -> Unit,
) {
    Box(modifier.heightIn(min = height), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visibleState = remember { MutableTransitionState(!animateIntro).apply { targetState = true } },
            enter = fadeIn(
                animationSpec = tween(
                    durationMillis = 500,
                    delayMillis = (250 + index * 110),
                    easing = FastOutSlowInEasing,
                ),
            ) + slideInVertically(
                initialOffsetY = { -it / 4 },
                animationSpec = tween(
                    durationMillis = 500,
                    delayMillis = (250 + index * 110),
                    easing = FastOutSlowInEasing,
                ),
            ) + scaleIn(
                initialScale = .9f,
                animationSpec = tween(
                    durationMillis = 500,
                    delayMillis = (250 + index * 110),
                    easing = FastOutSlowInEasing,
                ),
            ),
        ) {
            content()
        }
    }
}

