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
internal fun UpdatePromptDialog(openFailed: Boolean, opening: Boolean, onUpdate: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(20.dp)
        Column(
            Modifier.fillMaxWidth().widthIn(max = 354.dp).clip(shape)
                .background(Color(0xFF112033)).border(1.dp, Color(0xFF315D70), shape)
                .verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(Res.string.update_prompt), color = Color(0xFFE5F1FA),
                fontSize = 16.sp, lineHeight = 22.sp)
            if (openFailed) {
                Text(stringResource(Res.string.update_open_failed), color = Color(0xFFFFA5B3), fontSize = 14.sp)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1.15f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF00DCEB), Color(0xFF0654D6))))
                        .clickable(enabled = !opening, onClick = onUpdate).padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(Res.string.update_open_store), color = Color.White, fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
                Box(Modifier.weight(1f).heightIn(min = 48.dp).clickable(onClick = onDismiss).padding(8.dp),
                    contentAlignment = Alignment.Center) {
                    Text(stringResource(Res.string.update_not_now), color = Color(0xFFB4CFDF), fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Design: https://www.figma.com/design/Lkd0bevCBZZH40R4HNjSNy/impostor?node-id=83-73 */
@Composable
internal fun ReviewPromptDialog(openFailed: Boolean, onRate: () -> Unit, onNotNow: () -> Unit) {
    Dialog(onDismissRequest = onNotNow) {
        val shape = RoundedCornerShape(20.dp)
        Column(
            Modifier.fillMaxWidth().widthIn(max = 354.dp)
                .clip(shape)
                .background(Color(0xFF112033))
                .border(1.dp, Color(0xFF315D70), shape)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(Res.string.review_prompt), color = Color(0xFFE5F1FA),
                fontSize = 16.sp, lineHeight = 22.sp)
            if (openFailed) {
                Text(stringResource(Res.string.review_open_failed), color = Color(0xFFFFA5B3), fontSize = 14.sp)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1.15f).heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF00DCEB), Color(0xFF0654D6))))
                        .clickable(onClick = onRate).padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(Res.string.review_rate), color = Color.White, fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
                Box(Modifier.weight(1f).heightIn(min = 48.dp).clickable(onClick = onNotNow).padding(8.dp),
                    contentAlignment = Alignment.Center) {
                    Text(stringResource(Res.string.review_not_now), color = Color(0xFFB4CFDF), fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
internal fun MonthlyPriceNoticeDialog(
    renewalPrice: String,
    currentPrice: String,
    onDismiss: () -> Unit,
    onAcknowledge: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            val isCompact = maxWidth < 600.dp
            val shape = RoundedCornerShape(28.dp)
            Column(
                modifier = Modifier.fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .clip(shape)
                    .background(Color(0xFF0B1431))
                    .border(1.dp, Color(0xFF1A294E), shape)
                    .verticalScroll(rememberScrollState())
                    .padding(if (isCompact) 20.dp else 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("♛", color = PremiumGold, fontSize = 42.sp, lineHeight = 46.sp)
                Text(
                    text = stringResource(Res.string.monthly_price_notice_title),
                    color = Color.White,
                    fontSize = if (isCompact) 22.sp else 26.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(Res.string.monthly_price_notice_description),
                    color = Frost,
                    fontSize = if (isCompact) 15.sp else 18.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 24.sp,
                )
                if (isCompact) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MonthlyPriceNoticePriceCard(
                            modifier = Modifier.fillMaxWidth(),
                            label = stringResource(Res.string.monthly_price_notice_new_price),
                            price = currentPrice,
                            highlight = false,
                        )
                        MonthlyPriceNoticePriceCard(
                            modifier = Modifier.fillMaxWidth(),
                            label = stringResource(Res.string.monthly_price_notice_your_price),
                            price = renewalPrice,
                            highlight = true,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MonthlyPriceNoticePriceCard(
                            modifier = Modifier.weight(1f),
                            label = stringResource(Res.string.monthly_price_notice_new_price),
                            price = currentPrice,
                            highlight = false,
                        )
                        MonthlyPriceNoticePriceCard(
                            modifier = Modifier.weight(1f),
                            label = stringResource(Res.string.monthly_price_notice_your_price),
                            price = renewalPrice,
                            highlight = true,
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("✓", color = Color(0xFF62E7B5), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = stringResource(Res.string.monthly_price_notice_preserved),
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }
                Text(
                    text = stringResource(Res.string.monthly_price_notice_active_subscription, renewalPrice),
                    color = Frost,
                    fontSize = if (isCompact) 14.sp else 17.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 23.sp,
                )
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(30.dp))
                        .background(PremiumMagenta)
                        .clickable(role = SemanticsRole.Button, onClick = onAcknowledge)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(Res.string.monthly_price_notice_button),
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
internal fun MonthlyPriceNoticePriceCard(
    modifier: Modifier,
    label: String,
    price: String,
    highlight: Boolean,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier.heightIn(min = 132.dp)
            .clip(shape)
            .background(if (highlight) Color(0xFF1E4149) else Color(0xFF1B274A))
            .border(
                width = if (highlight) 1.dp else 0.dp,
                color = if (highlight) Color(0xFF37D7A6) else Color.Transparent,
                shape = shape,
            )
            .padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            color = if (highlight) Color(0xFF9DE3CD) else Frost,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
        )
        Text(
            text = price,
            color = if (highlight) Color(0xFF6DE8B9) else Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            text = stringResource(Res.string.monthly_price_notice_period),
            color = if (highlight) Color(0xFF9DE3CD) else Frost,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** Black Friday promotion; design: https://www.figma.com/design/Lkd0bevCBZZH40R4HNjSNy/impostor?node-id=2-193 */
@Composable
internal fun BlackFridayDialog(enabled: Boolean, onAccept: () -> Unit, onCancel: () -> Unit) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Column(
            Modifier.fillMaxWidth().widthIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(BlackFridaySurface)
                .border(1.dp, BlackFridayMuted.copy(alpha = .3f), RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState()),
        ) {
            Box(
                Modifier.fillMaxWidth().background(BlackFridayAccent).padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("BLACK FRIDAY", color = Color.Black, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            }
            Column(
                Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(Res.string.black_friday_eyebrow), color = BlackFridayMuted, fontSize = 11.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Text("5", color = BlackFridayAccent, fontSize = 120.sp, lineHeight = 120.sp, fontWeight = FontWeight.Black)
                    Text(stringResource(Res.string.black_friday_games), color = Color.White, fontSize = 24.sp,
                        lineHeight = 28.sp, fontWeight = FontWeight.Black)
                }
                Text(stringResource(Res.string.black_friday_title), color = Color.White, fontSize = 28.sp,
                    lineHeight = 32.sp, fontWeight = FontWeight.Black)
                Text(stringResource(Res.string.black_friday_description), color = BlackFridayMuted, fontSize = 16.sp)
                Box(Modifier.fillMaxWidth().height(1.dp).background(BlackFridayMuted.copy(alpha = .3f)))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(Res.string.black_friday_price), color = BlackFridayAccent, fontSize = 28.sp,
                        fontWeight = FontWeight.Black)
                    Text(stringResource(Res.string.black_friday_gift), color = BlackFridayMuted, fontSize = 11.sp,
                        fontWeight = FontWeight.Bold)
                }
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp))
                        .background(BlackFridayAccent).clickable(enabled = enabled, onClick = onAccept).padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(Res.string.black_friday_accept), color = Color.Black,
                        fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = enabled, onClick = onCancel),
                    contentAlignment = Alignment.Center) {
                    Text(stringResource(Res.string.black_friday_cancel), color = BlackFridayMuted,
                        fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}


@Composable
internal fun FreeLimitDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF16365A))
                .border(1.dp, Cyan.copy(alpha = .72f), RoundedCornerShape(28.dp))
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(stringResource(Res.string.free_limit_dialog_message), color = Color.White, fontSize = 17.sp)
            FrostButton(
                text = stringResource(Res.string.ok),
                onClick = onDismiss,
                style = FrostButtonStyle.Primary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun SexCategoryIntroDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Box(
            Modifier.fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(28.dp))
                .border(1.dp, Cyan.copy(alpha = .58f), RoundedCornerShape(28.dp)),
        ) {
            Image(
                painter = painterResource(Res.drawable.sex_category_background),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                Modifier.matchParentSize()
                    .background(Color(0xB20A1530)),
            )
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    stringResource(Res.string.new_category),
                    color = Frost.copy(alpha = .84f),
                    fontSize = 11.sp,
                    letterSpacing = 3.sp,
                )
                Text(
                    "SEX",
                    color = Color.White,
                    fontSize = 30.sp,
                    letterSpacing = 4.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    stringResource(Res.string.sex_category_description),
                    color = Color.White,
                    fontSize = 16.sp,
                )
                Box(
                    Modifier.fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Cyan.copy(alpha = .7f), RoundedCornerShape(18.dp))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(Res.drawable.sex_category_background),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(Modifier.matchParentSize().background(Color(0x66000000)))
                    Text(
                        stringResource(Res.string.ok),
                        color = Color.White,
                        fontSize = 18.sp,
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
internal fun GameRulesOverlay(duel: Boolean, onDismiss: () -> Unit) {
    Box(
        Modifier.fillMaxSize()
            .background(Ink.copy(alpha = .72f))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    waitForUpOrCancellation()
                    onDismiss()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth()
                .padding(24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF0E2350))
                .border(1.dp, Cyan.copy(alpha = .6f), RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                stringResource(if (duel) Res.string.duel_rules_title else Res.string.rules_title),
                color = Color.White, fontSize = 24.sp, letterSpacing = 2.sp,
            )
            listOf(
                if (duel) Res.string.duel_rules_step_1 else Res.string.rules_step_1,
                if (duel) Res.string.duel_rules_step_2 else Res.string.rules_step_2,
                if (duel) Res.string.duel_rules_step_3 else Res.string.rules_step_3,
                if (duel) Res.string.duel_rules_step_4 else Res.string.rules_step_4,
            ).forEach { Text(stringResource(it), color = Frost, fontSize = 16.sp) }
            FrostButton(
                text = stringResource(Res.string.close),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                style = FrostButtonStyle.Subtle,
            )
        }
    }
}

