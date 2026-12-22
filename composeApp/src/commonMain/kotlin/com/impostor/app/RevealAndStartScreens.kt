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


@Composable internal fun RevealScreen(
    session: GameSession,
    players: List<Player>,
    onRoute: (Route) -> Unit,
) {
    val assignment = session.assignments[session.revealIndex]
    val playerName = localizedPlayerName(players.firstOrNull { it.id == assignment.playerId }) ?: assignment.playerId
    var identityVisible by remember(session.sessionId, session.revealIndex) { mutableStateOf(true) }
    val reveal = remember(session.sessionId, session.revealIndex) { Animatable(0f) }
    var hasCompletedReveal by remember(session.sessionId, session.revealIndex) { mutableStateOf(false) }
    var holding by remember(session.sessionId, session.revealIndex) { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var active by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            active = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (!active) {
                holding = false
                identityVisible = true
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            holding = false
            lifecycle.removeObserver(observer)
        }
    }
    val canProceed = hasCompletedReveal
    val thermalFeedback = remember { platformThermalFeedback() }
    val scope = rememberCoroutineScope()

    val card: @Composable (Modifier) -> Unit = { modifier ->
        Box(
            modifier
                .clip(RoundedCornerShape(28.dp))
                .background(Color.White.copy(alpha = .08f))
                .pointerInput(session.sessionId, session.revealIndex, viewportSize, active) {
                    if (!active) return@pointerInput
                    var freezeJob: Job? = null
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        freezeJob?.cancel()
                        holding = true
                        thermalFeedback.start()
                        val thaw = scope.launch {
                            launch {
                                delay(333)
                                hasCompletedReveal = true
                            }
                            reveal.animateTo(1f, tween(1_000, easing = LinearEasing))
                        }
                        val pulseJob = scope.launch {
                            while (isActive) {
                                delay(120)
                                thermalFeedback.pulse()
                            }
                        }
                        try {
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (change.isConsumed || change.isOutOfBounds(size, extendedTouchPadding)) break
                                // Keep small finger movements from starting the parent scroll.
                                change.consume()
                                if (!change.pressed) break
                            }
                        } finally {
                            holding = false
                            pulseJob.cancel()
                            thaw.cancel()
                            thermalFeedback.complete()
                            freezeJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                reveal.animateTo(0f, tween(380, easing = FastOutLinearInEasing))
                            }
                        }
                    }
                },
            Alignment.Center,
        ) {
            if (canShowRevealSecret(holding, active, identityVisible)) Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .padding(28.dp)
                    .blur((10.dp * (1f - reveal.value)).coerceAtLeast(0.dp)),
            ) {
                Text(
                    session.prompt.revealText(assignment.role, session.hintsEnabled),
                    color = Color.White,
                    fontSize = 34.sp,
                )
                Text(
                    if (assignment.role == Role.AGENT) {
                        stringResource(Res.string.role_agent)
                    } else {
                        stringResource(Res.string.role_impostor)
                    },
                    color = if (assignment.role == Role.IMPOSTOR) Color(0xFFFF758F) else Cyan,
                    fontSize = 18.sp,
                    letterSpacing = 3.sp,
                )
            }
            FrostGlass(
                reveal = if (canShowRevealSecret(holding, active, identityVisible)) reveal.value else 0f,
            )
            if (identityVisible) {
                Text(
                    stringResource(Res.string.reveal_identity, playerName),
                    color = Ink,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
            }
        }
    }
    val instructionsAndAction: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            stringResource(Res.string.reveal_instructions),
            color = Frost.copy(alpha = .78f),
            fontSize = 12.sp,
            letterSpacing = 1.6.sp,
        )
        FrostButton(
            text = stringResource(
                if (session.revealIndex == session.assignments.lastIndex) {
                    Res.string.begin_round
                } else {
                    Res.string.next_player
                },
            ),
            onClick = {
                holding = false
                identityVisible = true
                val next = com.impostor.domain.RevealNextPlayerUseCase().invoke(session, canProceed)
                if (canProceed && next == session) onRoute(Route.GameStart(session)) else onRoute(Route.Reveal(next))
            },
            enabled = canProceed,
            modifier = Modifier.fillMaxWidth(),
        )
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().onSizeChanged {
            if (viewportSize != it) {
                holding = false
                identityVisible = true
                viewportSize = it
            }
        }.pointerInput(session.sessionId, session.revealIndex) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.any { it.pressed && !it.previousPressed }) identityVisible = false
                }
            }
        }.padding(horizontal = 24.dp),
    ) {
        val wide = hasTwoPanes(maxWidth.value, minPaneWidth = 280f, horizontalGaps = 24f)
        val cardHeight = (maxHeight - 48.dp - 160.dp).coerceIn(180.dp, 420.dp)
        val homeVerticalPadding = if (maxHeight < 740.dp) 8.dp else 20.dp
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(top = 24.dp, bottom = if (wide) 24.dp else homeVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(playerName, color = Frost, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp, modifier = Modifier.weight(1f))
                FrostCloseButton(onClick = {
                    holding = false
                    identityVisible = true
                    onRoute(Route.Home)
                })
            }
            RevealProgress(current = session.revealIndex + 1, total = session.assignments.size)
            if (wide) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    card(Modifier.weight(1f).height(cardHeight))
                    instructionsAndAction(Modifier.weight(1f))
                }
            } else {
                card(Modifier.fillMaxWidth().height(cardHeight))
                Spacer(Modifier.weight(1f))
                instructionsAndAction(Modifier.fillMaxWidth())
                RevealFooterSpace(2.dp)
            }
        }
    }
}

@Composable
internal fun RevealFooterSpace(topGap: androidx.compose.ui.unit.Dp) {
    // Reserve the home footer's measured height, including localized text.
    Box(Modifier.padding(top = topGap).alpha(0f).clearAndSetSemantics {}) {
        FrostButton(
            text = stringResource(Res.string.unlock_full_version),
            onClick = {},
            modifier = Modifier.fillMaxWidth(),
            style = FrostButtonStyle.Subtle,
            enabled = false,
        )
    }
}

@Composable
internal fun localizedPlayerName(player: Player?): String? {
    player ?: return null
    val index = player.id.removePrefix("p").toIntOrNull() ?: return player.displayName
    val localizedDefault = stringResource(Res.string.default_player, index)
    val legacyPolishDefault = stringResource(Res.string.legacy_polish_default_player, index)
    val englishDefault = stringResource(Res.string.english_default_player, index)
    return if (player.displayName == localizedDefault ||
        player.displayName == legacyPolishDefault ||
        player.displayName == englishDefault ||
        player.displayName == defaultPlayerToken(index)
    ) {
        localizedDefault
    } else {
        player.displayName
    }
}

@Composable
internal fun RevealProgress(current: Int, total: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(total) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (index < current) Cyan else Color.White.copy(alpha = .16f)),
            )
        }
        Text(
            "$current/$total",
            color = Frost.copy(alpha = .72f),
            fontSize = 12.sp,
            letterSpacing = 1.sp,
        )
    }
}


@Composable internal fun GameStartScreen(
    session: GameSession,
    players: List<Player>,
    onCompleted: suspend () -> Unit,
): Unit {
    var hasCompleted by remember(session.sessionId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val starterName = localizedPlayerName(players.firstOrNull { it.id == session.starterPlayerId })
        ?: session.starterPlayerId
    val impostorCount = session.assignments.count { it.role == Role.IMPOSTOR }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val homeVerticalPadding = if (maxHeight < 740.dp) 8.dp else 20.dp
        Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .heightIn(min = maxHeight)
            .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = homeVerticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(Res.string.game_started), color = Frost.copy(alpha = .78f), fontSize = 13.sp, letterSpacing = 6.sp)
        Spacer(Modifier.height(24.dp))
        Text(stringResource(Res.string.game_starter), color = Color(0xFF6DCBFF), fontSize = 27.sp)
        Spacer(Modifier.height(24.dp))
        val starterCardShape = RoundedCornerShape(34.dp)
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp)
                .clip(starterCardShape)
                .background(
                    Brush.verticalGradient(
                        listOf(glassOpacity(Color(0xFFB8CEE0).copy(alpha = .40f)), PanelBottom),
                    ),
                )
                .border(1.dp, glassOpacity(Color(0xFFD4F3FF).copy(alpha = .58f)), starterCardShape)
                .padding(vertical = 32.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("❄", color = Frost, fontSize = 72.sp)
            Spacer(Modifier.height(28.dp))
            Text(starterName, color = Color(0xFFF4FAFF), fontSize = 40.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "${stringResource(Res.string.game_start_hidden_impostor)} ",
            color = Color(0xFF64B9E8),
            fontSize = 18.sp,
        )
        Text(
            stringResource(
                if (impostorCount == 1) Res.string.game_start_impostor_singular
                else Res.string.game_start_impostor_plural,
                impostorCount,
            ),
            color = Frost,
            fontSize = 18.sp,
        )
        Spacer(Modifier.height(36.dp))
        Spacer(Modifier.weight(1f))
        FrostButton(
            text = stringResource(Res.string.end_game),
            onClick = {
                if (!hasCompleted) {
                    hasCompleted = true
                    scope.launch { onCompleted() }
                }
            },
            enabled = !hasCompleted,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(18.dp))
        Box(Modifier.alpha(0f).clearAndSetSemantics {}) {
            FrostButton(
                text = stringResource(Res.string.unlock_full_version),
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
                style = FrostButtonStyle.Subtle,
                enabled = false,
            )
        }
    }
    }
}
