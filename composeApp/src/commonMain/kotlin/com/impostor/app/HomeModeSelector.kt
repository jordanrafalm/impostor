package com.impostor.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import impostor.composeapp.generated.resources.Res
import impostor.composeapp.generated.resources.duel_mode_classic
import impostor.composeapp.generated.resources.duel_mode_classic_players
import impostor.composeapp.generated.resources.duel_mode_duel
import impostor.composeapp.generated.resources.duel_mode_duel_players
import org.jetbrains.compose.resources.stringResource

internal fun homeModeAfterSwipe(
    duelSelected: Boolean,
    drag: Float,
    threshold: Float,
    layoutDirection: LayoutDirection,
): Boolean {
    if (kotlin.math.abs(drag) < threshold) return duelSelected
    return if (layoutDirection == LayoutDirection.Ltr) drag < 0 else drag > 0
}

internal fun homeModeSlideDirection(duelSelected: Boolean, layoutDirection: LayoutDirection): Int =
    if (duelSelected == (layoutDirection == LayoutDirection.Ltr)) 1 else -1

@Composable
internal fun HomeModeSelector(duelSelected: Boolean, onSelect: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    val threshold = with(LocalDensity.current) { 48.dp.toPx() }
    val layoutDirection = LocalLayoutDirection.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    val slide by animateFloatAsState(if (duelSelected) 1f else 0f, tween(300), label = "home-mode-pill")
    Box(
        modifier.fillMaxWidth().clip(shape).background(Color(0xFF13243F))
            .border(1.dp, Color(0xFF547C9F), shape)
            .pointerInput(duelSelected, threshold, layoutDirection) {
                var drag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onHorizontalDrag = { change, amount ->
                        drag += amount
                        change.consume()
                    },
                    onDragEnd = {
                        val next = homeModeAfterSwipe(duelSelected, drag, threshold, layoutDirection)
                        if (next != duelSelected) currentOnSelect(next)
                    },
                )
            }
            .selectableGroup().padding(3.dp),
    ) {
        BoxWithConstraints(Modifier.matchParentSize()) {
            val half = constraints.maxWidth / 2
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(.5f)
                    .offset { IntOffset((half * slide * if (layoutDirection == LayoutDirection.Ltr) 1 else -1).roundToInt(), 0) }
                    .clip(RoundedCornerShape(14.dp)).background(Color(0xFF315D85)),
            )
        }
        Row {
        listOf(false, true).forEach { duel ->
            val selected = duelSelected == duel
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                    .selectable(selected, role = Role.Tab, onClick = { onSelect(duel) })
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val iconColor = if (selected) Color(0xFF73F5FF) else Color(0xFFA3BDD5)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(20.dp)) {
                        val stroke = 1.7.dp.toPx()
                        if (duel) {
                            drawLine(iconColor, Offset(size.width * .2f, size.height * .15f), Offset(size.width * .8f, size.height * .85f), stroke, cap = StrokeCap.Round)
                            drawLine(iconColor, Offset(size.width * .8f, size.height * .15f), Offset(size.width * .2f, size.height * .85f), stroke, cap = StrokeCap.Round)
                            drawLine(iconColor, Offset(size.width * .12f, size.height * .65f), Offset(size.width * .35f, size.height * .88f), stroke, cap = StrokeCap.Round)
                            drawLine(iconColor, Offset(size.width * .88f, size.height * .65f), Offset(size.width * .65f, size.height * .88f), stroke, cap = StrokeCap.Round)
                        } else {
                            drawCircle(iconColor, size.width * .15f, Offset(size.width * .5f, size.height * .3f), style = Stroke(stroke))
                            drawArc(iconColor, 190f, 160f, false, Offset(size.width * .2f, size.height * .52f), androidx.compose.ui.geometry.Size(size.width * .6f, size.height * .55f), style = Stroke(stroke, cap = StrokeCap.Round))
                            drawCircle(iconColor, size.width * .1f, Offset(size.width * .18f, size.height * .38f), style = Stroke(stroke))
                            drawCircle(iconColor, size.width * .1f, Offset(size.width * .82f, size.height * .38f), style = Stroke(stroke))
                        }
                    }
                    Text(
                        stringResource(if (duel) Res.string.duel_mode_duel else Res.string.duel_mode_classic),
                        color = if (selected) Color.White else Color(0xFFA3BDD5),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    stringResource(if (duel) Res.string.duel_mode_duel_players else Res.string.duel_mode_classic_players),
                    color = Color(0xFFA8C9E2),
                    fontSize = 12.sp,
                )
            }
        }
    }
    }
}
