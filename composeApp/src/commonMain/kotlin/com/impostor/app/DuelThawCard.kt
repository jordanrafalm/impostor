package com.impostor.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
internal fun DuelThawCard(
    cardId: String,
    active: Boolean,
    accessibilityLabel: String,
    height: androidx.compose.ui.unit.Dp,
    onRevealed: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val reveal = remember(cardId) { Animatable(0f) }
    val feedback = remember(cardId) { platformThermalFeedback() }
    val currentOnRevealed by rememberUpdatedState(onRevealed)
    var holding by remember(cardId) { mutableStateOf(false) }
    var accessibleReveal by remember(cardId) { mutableStateOf(false) }
    var size by remember(cardId) { mutableStateOf(IntSize.Zero) }
    val showing = active && (holding || accessibleReveal)

    LaunchedEffect(active, size) {
        holding = false
        accessibleReveal = false
        if (!active) reveal.snapTo(0f)
    }
    LaunchedEffect(showing) {
        if (showing) {
            feedback.start()
            val pulses = launch {
                while (isActive) {
                    delay(120)
                    feedback.pulse()
                }
            }
            try {
                reveal.animateTo(1f, tween(1_000, easing = LinearEasing))
                currentOnRevealed()
            } finally {
                pulses.cancel()
                feedback.complete()
            }
        } else {
            reveal.animateTo(0f, tween(380, easing = FastOutLinearInEasing))
        }
    }

    Box(
        Modifier.fillMaxWidth().height(height)
            .onSizeChanged { size = it }
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White.copy(alpha = .08f))
            .semantics {
                onClick(label = accessibilityLabel) {
                    if (active) accessibleReveal = !accessibleReveal
                    active
                }
            }
            .pointerInput(cardId, active, size) {
                if (!active) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    holding = true
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed || change.isOutOfBounds(this.size, extendedTouchPadding)) break
                            change.consume()
                            if (!change.pressed) break
                        }
                    } finally {
                        holding = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (showing) Box(Modifier.blur((10.dp * (1f - reveal.value)).coerceAtLeast(0.dp)), content = content)
        FrostGlass(if (showing) reveal.value else 0f)
    }
}
