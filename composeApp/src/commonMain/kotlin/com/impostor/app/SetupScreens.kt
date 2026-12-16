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
internal fun PlayersScreen(
    players: List<Player>,
    onBack: () -> Unit,
    onPlayers: (List<Player>) -> Unit,
) {
    var newPlayerName by rememberSaveable { mutableStateOf("") }
    var clearedDefaultPlayerIds by rememberSaveable(stateSaver = stringSetSaver) {
        mutableStateOf(emptySet<String>())
    }
    val newPlayerFallbackName = stringResource(Res.string.default_player, players.size + 1)

    val playerList: @Composable (Modifier) -> Unit = { modifier ->
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        players.forEachIndexed { index, player ->
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.verticalGradient(listOf(PanelTop, PanelBottom)))
                    .border(1.dp, PanelBorder, RoundedCornerShape(24.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(13.dp))
                        .background(glassOpacity(Color(0xFF65BFF5).copy(alpha = .18f)))
                        .border(1.dp, PanelBorder, RoundedCornerShape(13.dp)),
                ) {
                    Text("${index + 1}", color = Frost, fontSize = 16.sp)
                }
                Spacer(Modifier.width(12.dp))
                val defaultName = stringResource(Res.string.default_player, index + 1)
                val legacyPolishName = stringResource(Res.string.legacy_polish_default_player, index + 1)
                val englishDefaultName = stringResource(Res.string.english_default_player, index + 1)
                val isDefaultName = player.displayName == defaultName ||
                    player.displayName == legacyPolishName ||
                    player.displayName == englishDefaultName ||
                    player.displayName == defaultPlayerToken(index + 1)
                BasicTextField(
                    value = if (isDefaultName) defaultName else player.displayName,
                    onValueChange = { displayName ->
                        onPlayers(players.mapIndexed { playerIndex, current ->
                            if (playerIndex == index) {
                                current.copy(displayName = normalizePlayerName(displayName))
                            } else {
                                current
                            }
                        })
                    },
                    modifier = Modifier.weight(1f).onFocusChanged { focusState ->
                        if (
                            focusState.isFocused &&
                            player.id !in clearedDefaultPlayerIds &&
                            isDefaultName
                        ) {
                            clearedDefaultPlayerIds += player.id
                            onPlayers(players.mapIndexed { playerIndex, current ->
                                if (playerIndex == index) current.copy(displayName = "") else current
                            })
                        }
                    },
                    textStyle = TextStyle(color = Color.White, fontSize = 22.sp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                )
                FrostButton(
                    text = "X",
                    onClick = { if (players.size > 3) onPlayers(players.filterIndexed { i, _ -> i != index }) },
                    modifier = Modifier.size(48.dp),
                    closeButton = true,
                )
            }
        }
    }
    }
    val playerControls: @Composable (Modifier) -> Unit = { modifier ->
    Column(modifier) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(PanelTop, PanelBottom)))
                .border(1.dp, PanelBorder, RoundedCornerShape(22.dp))
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            BasicTextField(
                value = newPlayerName,
                onValueChange = { newPlayerName = normalizePlayerName(it) },
                modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(color = Color.White, fontSize = 17.sp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                decorationBox = { field ->
                    if (newPlayerName.isEmpty()) {
                        Text(stringResource(Res.string.player_name_placeholder), color = Frost.copy(alpha = .58f), fontSize = 17.sp)
                    }
                    field()
                },
            )
        }
        Spacer(Modifier.width(10.dp))
        FrostButton(
            text = "+",
            onClick = {
                val displayName = normalizePlayerName(newPlayerName)
                    .ifEmpty { newPlayerFallbackName }
                onPlayers(players + Player(nextPlayerId(players), displayName))
                newPlayerName = ""
            },
            modifier = Modifier.size(56.dp),
        )
    }
    }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val compactLayout = maxHeight < 740.dp
        val verticalPadding = if (imeVisible) 0.dp else if (compactLayout) 8.dp else 20.dp
        val snowmanLaneHeight = if (imeVisible) 0.dp else if (compactLayout) 40.dp else 52.dp
        val wide = hasTwoPanes(maxWidth.value, minPaneWidth = 284f, horizontalGaps = 24f)
        Column(
            Modifier.fillMaxSize().imePadding().padding(horizontal = 24.dp, vertical = verticalPadding),
        ) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().height(56.dp)) {
                    FrostButton("‹", onBack, Modifier.align(Alignment.CenterStart).size(52.dp), closeButton = true)
                    Text(stringResource(Res.string.players_title), color = Color.White, fontSize = 28.sp,
                        letterSpacing = 1.sp, modifier = Modifier.align(Alignment.Center))
                    Text(players.size.toString(), color = Frost, fontSize = 18.sp,
                        modifier = Modifier.align(Alignment.CenterEnd))
                }
                Spacer(Modifier.height(18.dp))
                if (wide) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        playerControls(Modifier.weight(1f))
                        playerList(Modifier.weight(1f))
                    }
                } else {
                    playerList(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(18.dp))
                    playerControls(Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(snowmanLaneHeight))
            FrostButton(
                text = stringResource(Res.string.done),
                onClick = {
                    val updatedPlayers = appendPendingPlayer(players, newPlayerName)
                    if (updatedPlayers.size != players.size) onPlayers(updatedPlayers)
                    onBack()
                },
                modifier = Modifier.fillMaxWidth(),
                style = FrostButtonStyle.Subtle,
            )
            if (!imeVisible) {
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
}

@Composable
internal fun CategoriesScreen(
    options: List<Pair<String, String>>,
    selected: Set<String>,
    unlocked: Set<String>,
    trialState: TrialState,
    premiumUnlocked: Boolean,
    onBack: () -> Unit,
    onOpenPremium: () -> Unit,
    onSelected: (Set<String>) -> Unit,
    singleSelection: Boolean = false,
    selectionEnabled: Boolean = true,
) {
    var showWalkingLady by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)) {
        val columns = categoryColumnCount(maxWidth.value)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(Res.string.categories_title),
            color = Color.White,
            fontSize = 28.sp,
            letterSpacing = 1.sp,
            modifier = Modifier.weight(1f),
        )
        if (!singleSelection) FrostCloseButton(onClick = onBack)
    }
    Spacer(Modifier.height(18.dp))
    if (!singleSelection) Text(
        if (premiumUnlocked) stringResource(Res.string.premium_unlocks_all_categories)
        else if (trialState.hasFreeCategories)
            stringResource(Res.string.categories_remaining_games, trialState.remainingFreeGames)
        else stringResource(Res.string.categories_free_limit),
        color = Frost,
        fontSize = 14.sp,
    )
    Spacer(Modifier.height(18.dp))
    if (!singleSelection && !trialState.hasFreeCategories && !premiumUnlocked) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(glassOpacity(Color(0xFF16365A).copy(alpha = .86f)))
                .border(1.dp, glassOpacity(Cyan.copy(alpha = .72f)), RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(Res.string.category_requires_premium), color = Color.White, fontSize = 16.sp)
            FrostButton(
                text = stringResource(Res.string.unlock_premium),
                onClick = onOpenPremium,
                style = FrostButtonStyle.Primary,
                fontSize = 16.sp,
                letterSpacing = 3.sp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(14.dp))
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val categoryButtonHeight = 72.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val categoryButton: @Composable (Pair<String, String>, Modifier) -> Unit = { (name, id), modifier ->
            val isUnlocked = id in unlocked
            val buttonName = name
            FrostButton(
                text = when {
                    !isUnlocked && id in selected -> "🔒  ✓  $buttonName"
                    !isUnlocked -> "🔒  $buttonName"
                    id in selected -> "✓  $buttonName"
                    else -> buttonName
                },
                onClick = {
                    if (isUnlocked || (!singleSelection && id in selected)) {
                        onSelected(if (singleSelection) setOf(id) else toggleCategorySelection(selected, id))
                    } else {
                        onOpenPremium()
                    }
                },
                onLongPress = if (!singleSelection && id == "adult") ({ showWalkingLady = true }) else null,
                enabled = selectionEnabled,
                modifier = modifier.height(categoryButtonHeight),
                backgroundImage = when {
                    id == "influencers-pl" -> painterResource(Res.drawable.influencers_button_background)
                    id == "actors-pl" -> painterResource(Res.drawable.actors_button_background)
                    id == "christmas" -> painterResource(Res.drawable.christmas_category_background)
                    id == "sex" -> painterResource(Res.drawable.sex_button_background)
                    id == "adult" -> painterResource(Res.drawable.adult_button_background)
                    id == "sports" -> painterResource(Res.drawable.sports_button_background)
                    id == "technology" -> painterResource(Res.drawable.technology_button_background)
                    id == "food" -> painterResource(Res.drawable.food_button_background)
                    id == "animals" -> painterResource(Res.drawable.animals_button_background)
                    id == "places" -> painterResource(Res.drawable.places_button_background)
                    id == "international_stars" -> painterResource(Res.drawable.international_stars_button_background)
                    id == "flirt" -> painterResource(Res.drawable.flirt_button_background)
                    id == "professions" -> painterResource(Res.drawable.professions_button_background)
                    id == "nature" -> painterResource(Res.drawable.nature_button_background)
                    id == "music" -> painterResource(Res.drawable.music_button_background)
                    id == "everyday" -> painterResource(Res.drawable.everyday_button_background)
                    else -> null
                },
                selected = id in selected,
            )
        }
        val (popularOptions, otherOptions) = categorySections(options) { it.second }
        Text(
            stringResource(Res.string.categories_most_popular, remember { currentLocalMoment().dateLabel }),
            color = Cyan,
            fontSize = 14.sp,
        )
        popularOptions.chunked(columns).forEach { categoryRow ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                categoryRow.forEach { categoryButton(it, Modifier.weight(1f)) }
                repeat(columns - categoryRow.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (otherOptions.isNotEmpty()) {
            Text(stringResource(Res.string.categories_rest), color = Cyan, fontSize = 14.sp)
        }
        otherOptions.chunked(columns).forEach { categoryRow ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                categoryRow.forEach { categoryButton(it, Modifier.weight(1f)) }
                repeat(columns - categoryRow.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
        Spacer(Modifier.height(16.dp))
        if (!singleSelection) FrostButton(text = stringResource(Res.string.done), onClick = onBack, modifier = Modifier.fillMaxWidth(), style = FrostButtonStyle.Subtle)
        }
        }
        if (showWalkingLady) {
            Box(Modifier.fillMaxSize().zIndex(1f)) {
                WalkingLadyOverlay(onDismiss = { showWalkingLady = false })
            }
        }
    }
}

