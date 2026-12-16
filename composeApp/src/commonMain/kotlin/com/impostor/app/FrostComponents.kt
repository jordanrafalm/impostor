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


internal enum class FrostButtonStyle {
    Primary,
    Glass,
    Subtle,
}

internal fun glassPanelBrush(): Brush = Brush.verticalGradient(listOf(PanelTop, PanelBottom))

internal fun Modifier.frostSettingBackground(): Modifier {
    val shape = RoundedCornerShape(24.dp)
    return clip(shape).background(glassPanelBrush()).border(1.dp, PanelBorder, shape)
}

/** Shared interactive control with a left-to-right ice-light sweep on hover transitions and taps. */
@Composable
internal fun FrostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: FrostButtonStyle = FrostButtonStyle.Glass,
    enabled: Boolean = true,
    closeButton: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    autoPulse: Boolean = false,
    pulseDelayMillis: Long = 0L,
    fontSize: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    backgroundImage: Painter? = null,
    selected: Boolean = false,
    subtitle: String? = null,
) {
    FrostButtonSurface(
        onClick = onClick,
        modifier = modifier,
        style = style,
        enabled = enabled,
        closeButton = closeButton,
        onLongPress = onLongPress,
        autoPulse = autoPulse,
        pulseDelayMillis = pulseDelayMillis,
        backgroundImage = backgroundImage,
        selected = selected,
    ) {
        val buttonLabel: @Composable () -> Unit = {
            Text(
                text = text,
                color = if (enabled) {
                    if (style == FrostButtonStyle.Primary) Ink else Frost
                } else {
                    (if (style == FrostButtonStyle.Primary) Ink else Frost).copy(alpha = .4f)
                },
                fontSize = if (fontSize != TextUnit.Unspecified) fontSize else when {
                    closeButton -> 26.sp
                    style == FrostButtonStyle.Primary -> 22.sp
                    else -> 15.sp
                },
                letterSpacing = if (letterSpacing != TextUnit.Unspecified) letterSpacing else when {
                    closeButton -> 0.sp
                    style == FrostButtonStyle.Primary -> 6.sp
                    else -> 2.sp
                },
                lineHeight = if (closeButton) 26.sp else TextUnit.Unspecified,
                style = if (closeButton) {
                    LocalTextStyle.current.copy(
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Center,
                            trim = LineHeightStyle.Trim.Both,
                        ),
                    )
                } else {
                    LocalTextStyle.current
                },
                textAlign = TextAlign.Center,
                maxLines = 3,
            )
        }
        if (subtitle != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                buttonLabel()
                Text(
                    subtitle,
                    color = Frost.copy(alpha = if (enabled) .8f else .4f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            buttonLabel()
        }
    }
}

@Composable
internal fun FrostButtonSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: FrostButtonStyle = FrostButtonStyle.Glass,
    enabled: Boolean = true,
    closeButton: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    autoPulse: Boolean = false,
    pulseDelayMillis: Long = 0L,
    backgroundImage: Painter? = null,
    selected: Boolean = false,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) .965f else 1f, tween(120), label = "button-press")
    val sweep = remember { Animatable(-.45f) }
    val scope = rememberCoroutineScope()
    var hoverWasObserved by remember { mutableStateOf(false) }
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongPress by rememberUpdatedState(onLongPress)

    fun runSweep() {
        scope.launch {
            sweep.snapTo(-.45f)
            sweep.animateTo(1.45f, tween(durationMillis = 620, easing = FastOutSlowInEasing))
        }
    }

    LaunchedEffect(hovered) {
        if (hoverWasObserved) runSweep()
        hoverWasObserved = true
    }

    if (autoPulse) {
        LaunchedEffect(Unit) {
            while (isActive) {
                delay(2500 + pulseDelayMillis)
                runSweep()
            }
        }
    }

    val shape = RoundedCornerShape(if (closeButton) 18.dp else if (style == FrostButtonStyle.Subtle) 28.dp else 24.dp)
    val background = when (style) {
        FrostButtonStyle.Primary -> Brush.verticalGradient(listOf(Color(0xFF84D7FF), Color(0xFF3D9BDF)))
        FrostButtonStyle.Glass -> glassPanelBrush()
        FrostButtonStyle.Subtle -> Brush.horizontalGradient(
            listOf(glassOpacity(PanelTop.copy(alpha = .55f)), PanelBottom),
        )
    }
    val textColor = if (style == FrostButtonStyle.Primary) Ink else Frost

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(background)
            .then(
                if (backgroundImage != null) {
                    Modifier.paint(backgroundImage, sizeToIntrinsics = false, contentScale = ContentScale.FillBounds)
                } else {
                    Modifier
                },
            )
            .border(
                if (selected) 3.dp else 1.dp,
                if (selected) Color(0xFF80D8FF) else if (style == FrostButtonStyle.Primary) Color(0xFFD5F5FF) else PanelBorder,
                shape,
            )
            .hoverable(interactionSource, enabled)
            .then(if (onLongPress == null) {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                ) {
                    runSweep()
                    onClick()
                }
            } else {
                Modifier.semantics {
                    role = androidx.compose.ui.semantics.Role.Button
                    onClick {
                        if (enabled) {
                            runSweep()
                            currentOnClick()
                            true
                        } else {
                            false
                        }
                    }
                }.pointerInput(enabled) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val completedBeforeLongPress = withTimeoutOrNull(2_000) {
                            waitForUpOrCancellation() != null
                        }
                        when (completedBeforeLongPress) {
                            true -> if (enabled) {
                                runSweep()
                                currentOnClick()
                            }
                            null -> {
                                if (enabled) currentOnLongPress?.invoke()
                                waitForUpOrCancellation()
                            }
                            false -> Unit
                        }
                    }
                }
            })
            .frostSweep(
                sweep.value,
                shapeRadius = if (closeButton) 18.dp else if (style == FrostButtonStyle.Subtle) 28.dp else 24.dp,
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        content()
    }
}

@Composable
internal fun FrostCloseButton(onClick: () -> Unit) {
    FrostButton(
        text = "X",
        onClick = onClick,
        modifier = Modifier.size(56.dp),
        closeButton = true,
    )
}

@Composable
internal fun FrostSettingButton(
    label: String,
    value: String,
    onClick: () -> Unit,
    autoPulse: Boolean = false,
    pulseDelayMillis: Long = 0L,
    subtitle: String? = null,
) {
    FrostButtonSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
        style = FrostButtonStyle.Glass,
        autoPulse = autoPulse,
        pulseDelayMillis = pulseDelayMillis,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(label, color = Color(0xFFF2FAFF), fontSize = 21.sp)
                subtitle?.let {
                    Text(
                        it,
                        color = Frost.copy(alpha = .8f),
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(18.dp))
                    .background(glassOpacity(Color(0xFF65BFF5).copy(alpha = .18f)))
                    .border(1.dp, PanelBorder, RoundedCornerShape(22.dp)),
            ) {
                Text(value, color = Frost, fontSize = if (value == "→") 28.sp else 22.sp)
            }
        }
    }
}

@Composable
internal fun FrostToggleSetting(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(PanelTop, PanelBottom)))
            .border(1.dp, PanelBorder, shape)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = Color(0xFFF2FAFF), fontSize = 21.sp)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ink,
                checkedTrackColor = Cyan,
                checkedBorderColor = Frost,
                uncheckedThumbColor = Frost,
                uncheckedTrackColor = PanelBottom,
                uncheckedBorderColor = PanelBorder,
            ),
        )
    }
}

@Composable
internal fun FrostImpostorSetting(
    impostorCount: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) = FrostCountSetting(stringResource(Res.string.impostors), impostorCount, onDecrease, onIncrease)

@Composable
internal fun FrostCountSetting(
    label: String,
    count: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(PanelTop, PanelBottom)))
            .border(1.dp, PanelBorder, shape)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, modifier = Modifier.weight(1f).padding(end = 8.dp), color = Color(0xFFF2FAFF), fontSize = 21.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FrostButton(text = "−", onClick = onDecrease, modifier = Modifier.width(54.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(54.dp).clip(RoundedCornerShape(18.dp))
                    .background(glassOpacity(Color(0xFF65BFF5).copy(alpha = .18f)))
                    .border(1.dp, PanelBorder, RoundedCornerShape(18.dp)),
            ) {
                Text(count.toString(), color = Frost, fontSize = 24.sp)
            }
            FrostButton(text = "+", onClick = onIncrease, modifier = Modifier.width(54.dp))
        }
    }
}

internal fun Modifier.frostSweep(progress: Float, shapeRadius: androidx.compose.ui.unit.Dp = 24.dp) = drawWithCache {
    val sweepWidth = size.width * .38f
    val x = -sweepWidth + (size.width + sweepWidth * 2) * progress
    val sweepBrush = Brush.linearGradient(
        colors = listOf(Color.Transparent, Color.White.copy(alpha = .26f), Cyan.copy(alpha = .15f), Color.Transparent),
        start = Offset(x - sweepWidth, 0f),
        end = Offset(x + sweepWidth, size.height),
    )
    val clipPath = androidx.compose.ui.graphics.Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                0f,
                0f,
                size.width,
                size.height,
                shapeRadius.toPx(),
                shapeRadius.toPx(),
            ),
        )
    }
    onDrawWithContent {
        drawContext.canvas.save()
        drawContext.canvas.clipPath(clipPath)
        drawContent()
        drawRect(sweepBrush)
        drawContext.canvas.restore()
    }
}


@Composable
internal fun FrostGlass(
    reveal: Float,
) {
    androidx.compose.foundation.Canvas(
        Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        val thaw = reveal.coerceIn(0f, 1f)
        val frostColor = Color(0xFFEAF5FF)
        val lineColor = Color(0xFFCFEAFF).copy(alpha = .42f)
        drawRoundRect(
            brush = Brush.radialGradient(
                listOf(
                    frostColor.copy(alpha = .98f),
                    Color(0xFFC2DDF1).copy(alpha = .94f),
                    Color(0xFF6D92BF).copy(alpha = .9f),
                    Color(0xFF39568A).copy(alpha = .94f),
                ),
                center = Offset(size.width * .3f, size.height * .22f),
                radius = size.maxDimension,
            ),
            size = size,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.minDimension * .055f),
        )

        val cracks = listOf(
            androidx.compose.ui.geometry.Offset(.10f, .22f) to androidx.compose.ui.geometry.Offset(.42f, .38f),
            androidx.compose.ui.geometry.Offset(.92f, .28f) to androidx.compose.ui.geometry.Offset(.66f, .44f),
            androidx.compose.ui.geometry.Offset(.16f, .78f) to androidx.compose.ui.geometry.Offset(.38f, .62f),
            androidx.compose.ui.geometry.Offset(.82f, .88f) to androidx.compose.ui.geometry.Offset(.62f, .66f),
        )
        cracks.forEach { (start, end) ->
            drawLine(
                lineColor,
                androidx.compose.ui.geometry.Offset(size.width * start.x, size.height * start.y),
                androidx.compose.ui.geometry.Offset(size.width * end.x, size.height * end.y),
                strokeWidth = 2.5f,
            )
        }

        listOf(.16f to .16f, .78f to .2f, .3f to .67f, .76f to .75f).forEach { (x, y) ->
            drawCircle(
                color = frostColor.copy(alpha = .2f),
                radius = size.minDimension * .025f,
                center = Offset(size.width * x, size.height * y),
            )
        }
        val thawPoints = listOf(
            Triple(.5f, .5f, 0f),
            Triple(.18f, .3f, .18f),
            Triple(.8f, .32f, .3f),
            Triple(.3f, .8f, .42f),
            Triple(.76f, .74f, .54f),
        )
        thawPoints.forEach { (x, y, delay) ->
            val progress = ((thaw - delay) / (1f - delay)).coerceIn(0f, 1f)
            if (progress == 0f) return@forEach
            val radius = progress * size.maxDimension * if (delay == 0f) .72f else .36f
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to Color.Black,
                        .72f to Color.Black,
                        1f to Color.Transparent,
                    ),
                    center = Offset(size.width * x, size.height * y),
                    radius = radius,
                ),
                radius = radius,
                center = Offset(size.width * x, size.height * y),
                blendMode = BlendMode.DstOut,
            )
        }
    }
}

