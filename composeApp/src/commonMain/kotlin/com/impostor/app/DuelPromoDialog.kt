package com.impostor.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.impostor.domain.CLASSIC_DUEL_WINNING_SCORE
import impostor.composeapp.generated.resources.Res
import impostor.composeapp.generated.resources.duel_promo_badge
import impostor.composeapp.generated.resources.duel_promo_f1_text
import impostor.composeapp.generated.resources.duel_promo_f1_title
import impostor.composeapp.generated.resources.duel_promo_f2_text
import impostor.composeapp.generated.resources.duel_promo_f2_title
import impostor.composeapp.generated.resources.duel_promo_f3_text
import impostor.composeapp.generated.resources.duel_promo_f3_title
import impostor.composeapp.generated.resources.duel_promo_later
import impostor.composeapp.generated.resources.duel_promo_subtitle
import impostor.composeapp.generated.resources.duel_promo_try
import org.jetbrains.compose.resources.stringResource

private val PromoCyan = Color(0xFF72EFFF)

@Composable
internal fun DuelPromoDialog(onTry: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier.fillMaxWidth().widthIn(max = 400.dp).clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF12305F), Color(0xFF071533))))
                .border(1.dp, PromoCyan.copy(alpha = .5f), shape)
                .verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("IMPOSTOR", color = Color(0xFFBDDAF1), fontSize = 14.sp, letterSpacing = 6.sp)
            Box(
                Modifier.clip(RoundedCornerShape(50)).border(1.dp, PromoCyan.copy(alpha = .7f), RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Text("✨ ${stringResource(Res.string.duel_promo_badge)} ✨", color = Color.White,
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, textAlign = TextAlign.Center)
            }
            Text("DUEL", color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic)
            Text(stringResource(Res.string.duel_promo_subtitle), color = Color(0xFFBDDAF1), fontSize = 15.sp, textAlign = TextAlign.Center)
            DuelPromoCards()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DuelPromoFeature("👥", stringResource(Res.string.duel_promo_f1_title), stringResource(Res.string.duel_promo_f1_text))
                DuelPromoFeature("🎭", stringResource(Res.string.duel_promo_f2_title), stringResource(Res.string.duel_promo_f2_text))
                DuelPromoFeature(
                    "🏆",
                    stringResource(Res.string.duel_promo_f3_title, CLASSIC_DUEL_WINNING_SCORE),
                    stringResource(Res.string.duel_promo_f3_text),
                )
            }
            FrostButton(
                stringResource(Res.string.duel_promo_try), onTry, Modifier.fillMaxWidth(),
                style = FrostButtonStyle.Primary, autoPulse = true,
            )
            FrostButton(stringResource(Res.string.duel_promo_later), onDismiss, Modifier.fillMaxWidth(), style = FrostButtonStyle.Subtle)
        }
    }
}

@Composable
private fun DuelPromoCards() {
    Box(Modifier.fillMaxWidth().height(112.dp), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(46.dp)) {
            DuelPromoCard(Color(0xFF3C86FF), -8f)
            DuelPromoCard(Color(0xFFB66BFF), 8f)
        }
        Canvas(Modifier.size(56.dp)) {
            val stroke = 5.dp.toPx()
            drawLine(Color(0xFFD7EEFF), Offset(size.width * .15f, size.height * .1f), Offset(size.width * .85f, size.height * .9f), stroke, StrokeCap.Round)
            drawLine(Color(0xFFD7EEFF), Offset(size.width * .85f, size.height * .1f), Offset(size.width * .15f, size.height * .9f), stroke, StrokeCap.Round)
        }
    }
}

@Composable
private fun DuelPromoCard(color: Color, angle: Float) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier.size(84.dp, 104.dp).rotate(angle).clip(shape)
            .background(Brush.verticalGradient(listOf(color.copy(alpha = .55f), color.copy(alpha = .2f))))
            .border(1.5.dp, color, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text("👤", fontSize = 40.sp)
    }
}

@Composable
private fun DuelPromoFeature(icon: String, title: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1B3A66))
                .border(1.dp, Color(0xFF3C6A9E), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) { Text(icon, fontSize = 22.sp) }
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(text, color = Color(0xFFBDDAF1), fontSize = 13.sp)
        }
    }
}
