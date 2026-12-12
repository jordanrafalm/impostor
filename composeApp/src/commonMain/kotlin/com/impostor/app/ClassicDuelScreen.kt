package com.impostor.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.impostor.domain.ClassicDuelGame
import com.impostor.domain.ClassicDuelHandoffPurpose
import com.impostor.domain.ClassicDuelMatch
import com.impostor.domain.ClassicDuelPhase
import com.impostor.domain.ClassicDuelVote
import com.impostor.domain.DuelRole
import com.impostor.domain.DuelSeat
import impostor.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

internal fun formatDuelNameInput(name: String): String =
    name.trimStart().replaceFirstChar { it.titlecase() }

@Composable
internal fun DuelPlayerFields(
    firstName: String,
    secondName: String,
    onFirstName: (String) -> Unit,
    onSecondName: (String) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(firstName to onFirstName, secondName to onSecondName).forEachIndexed { index, (name, update) ->
            val label = stringResource(Res.string.default_player, index + 1)
            BasicTextField(
                value = name,
                onValueChange = { update(formatDuelNameInput(it)) },
                textStyle = TextStyle(color = Color.White, fontSize = 18.sp, textAlign = TextAlign.Center),
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.weight(1f).heightIn(min = 72.dp).frostSettingBackground()
                    .semantics { contentDescription = label }
                    .padding(horizontal = 12.dp),
                decorationBox = { field ->
                    Box(Modifier.fillMaxWidth().heightIn(min = 72.dp), contentAlignment = Alignment.Center) {
                        if (name.isEmpty()) Text(label, color = Color(0xFFBDDAF1), fontSize = 18.sp)
                        field()
                    }
                },
            )
        }
    }
}

/**
 * Presentation boundary: the caller owns transitions, persistence, lifecycle and navigation.
 * The match and secret drafts must never be copied into rememberSaveable or a route.
 */
internal data class ClassicDuelActions(
    val revealRole: (DuelSeat) -> Unit,
    val hideRole: (DuelSeat) -> Unit,
    val completeAssociations: () -> Unit,
    val revealVote: (DuelSeat) -> Unit,
    val vote: (DuelSeat, ClassicDuelVote, String?) -> Unit,
    val continueDecision: (DuelSeat) -> Unit,
    val guess: (DuelSeat, String?) -> Unit,
    val completePass: (DuelSeat) -> Unit,
    val revealResults: () -> Unit,
    val next: () -> Unit,
    val changeCategory: () -> Unit,
    val rematch: () -> Unit,
    val exit: () -> Unit,
)

@Composable
internal fun ClassicDuelScreen(
    match: ClassicDuelMatch,
    selectedCategorySummary: String,
    active: Boolean,
    initiallyCovered: Boolean,
    canExit: Boolean,
    onRequestExit: () -> Unit,
    actions: ClassicDuelActions,
) {
    val phase = match.phase
    val privateSeat = when (phase) {
        is ClassicDuelPhase.PrivateRoleCard -> phase.player
        is ClassicDuelPhase.PrivateVote -> phase.player
        is ClassicDuelPhase.PrivateGuess -> phase.player
        is ClassicDuelPhase.PrivatePass -> phase.player
        else -> null
    }
    var selected by remember(phase) { mutableStateOf<ClassicDuelVote?>(null) }
    var guess by remember(phase) { mutableStateOf("") }
    var roleRevealed by remember(phase) { mutableStateOf(false) }
    var covered by remember { mutableStateOf(initiallyCovered || !active) }
    LaunchedEffect(active, phase) { if (!active) covered = true }
    fun player(seat: DuelSeat): String = match.setup.players[if (seat == DuelSeat.FIRST) 0 else 1].displayName
    val showCover = !active || covered
    LaunchedEffect(showCover) { if (showCover) roleRevealed = false }
    LaunchedEffect(phase, showCover, canExit) {
        if (!showCover && canExit) {
            when (phase) {
                is ClassicDuelPhase.PrivatePass -> actions.completePass(phase.player)
                ClassicDuelPhase.Adjudication, ClassicDuelPhase.ReadyToRevealResults -> actions.revealResults()
                else -> Unit
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
    val homeVerticalPadding = if (maxHeight < 740.dp) 8.dp else 20.dp
    val cardHeight = (maxHeight - 48.dp - 160.dp).coerceIn(180.dp, 420.dp)
    Column(
        Modifier.fillMaxSize().imePadding().padding(horizontal = 24.dp).padding(top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("IMPOSTOR DUEL", Modifier.weight(1f), color = Color(0xFF72EFFF), fontWeight = FontWeight.Bold, fontSize = 21.sp)
            val exitLabel = stringResource(Res.string.duel_leave_title)
            FrostButton(
                "X", onRequestExit, Modifier.size(56.dp).semantics { contentDescription = exitLabel },
                enabled = active, closeButton = true,
            )
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        AnimatedContent(
            targetState = Triple(showCover, phase, match),
            transitionSpec = {
                (fadeIn(tween(130, delayMillis = 90)) togetherWith fadeOut(tween(90)))
                    .using(SizeTransform(clip = false) { _, _ -> snap() })
            },
            modifier = Modifier.fillMaxWidth(),
            label = "duel-phase-content",
        ) { (showCover, phase, match) ->
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) content@{
        if (showCover) {
            DuelTitle(if (privateSeat != null) stringResource(Res.string.duel_handoff, player(privateSeat)) else stringResource(Res.string.duel_continue))
            DuelText(stringResource(Res.string.duel_privacy))
            return@content
        }
        when (phase) {
            is ClassicDuelPhase.Handoff -> {
                DuelHandoffIcon()
                DuelTitle(stringResource(Res.string.duel_handoff, player(phase.player)))
                DuelText(stringResource(Res.string.duel_privacy))
            }
            is ClassicDuelPhase.PrivateRoleCard -> {
                DuelTitle(player(phase.player))
                DuelText(stringResource(Res.string.duel_hold))
                DuelThawCard(
                    cardId = "${match.roundNumber}-${phase.player}",
                    active = active,
                    accessibilityLabel = stringResource(Res.string.duel_hold),
                    height = cardHeight,
                    onRevealed = { roleRevealed = true },
                ) {
                    val card = ClassicDuelGame.privateCardFor(match, phase.player)
                    val accent = if (card.role == DuelRole.INNOCENT) Color(0xFF72EFFF) else Color(0xFFFF9BC4)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DuelRoleIcon(card.role, accent)
                        Text(
                            stringResource(if (card.role == DuelRole.INNOCENT) Res.string.duel_innocent else Res.string.duel_impostor),
                            color = accent, fontSize = 21.sp, fontWeight = FontWeight.Bold,
                        )
                        DuelText(card.categoryName)
                        DuelTitle(card.secretWord ?: stringResource(Res.string.duel_bluff))
                        if (card.role == DuelRole.INNOCENT) {
                            Text(
                                stringResource(Res.string.duel_innocent_instruction),
                                color = Color(0xFFBDDAF1), fontSize = 13.sp, textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
            is ClassicDuelPhase.AssociationTurn -> {
                DuelTitle(stringResource(Res.string.duel_round, match.roundNumber))
                DuelScore(match, ::player)
                DuelText(ClassicDuelGame.currentCategoryName(match))
                DuelTitle(stringResource(if (phase.index == 0) Res.string.duel_turn_start else Res.string.duel_turn, player(phase.player)))
                DuelText(stringResource(Res.string.duel_association_instructions, match.setup.associationsPerPlayer))
                if (phase.index > 0) {
                    DuelText(stringResource(
                        Res.string.duel_associations_remaining,
                        player(match.currentStarter),
                        match.setup.associationsPerPlayer - (phase.index + 1) / 2,
                        player(match.currentStarter.other()),
                        match.setup.associationsPerPlayer - phase.index / 2,
                    ))
                }
                DuelText(stringResource(Res.string.duel_clue_rules))
            }
            is ClassicDuelPhase.PrivateVote -> {
                DuelText(stringResource(Res.string.duel_turn, player(phase.player)))
                DuelTitle(stringResource(Res.string.duel_vote_title))
                DuelButton(stringResource(Res.string.duel_vote_knows), selected = selected == ClassicDuelVote.OPPONENT_KNOWS_WORD) { selected = ClassicDuelVote.OPPONENT_KNOWS_WORD }
                DuelButton(stringResource(Res.string.duel_vote_impostor), selected = selected == ClassicDuelVote.OPPONENT_IS_IMPOSTOR) { selected = ClassicDuelVote.OPPONENT_IS_IMPOSTOR }
                if (ClassicDuelGame.canGuessDuringVote(match, phase.player)) {
                    DuelTitle(stringResource(Res.string.duel_guess_title))
                    DuelText(stringResource(Res.string.duel_guess_optional))
                    BasicTextField(
                        value = guess,
                        onValueChange = { guess = it },
                        textStyle = TextStyle(color = Color.White, fontSize = 20.sp),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                        modifier = Modifier.fillMaxWidth().background(Color(0xFF203D60), RoundedCornerShape(14.dp)).padding(16.dp),
                    )
                }
            }
            is ClassicDuelPhase.PrivateGuess -> {
                DuelTitle(stringResource(Res.string.duel_guess_title))
                DuelText(stringResource(Res.string.duel_guess_once))
                BasicTextField(
                    value = guess,
                    onValueChange = { guess = it },
                    textStyle = TextStyle(color = Color.White, fontSize = 20.sp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF203D60), RoundedCornerShape(14.dp)).padding(16.dp),
                )
            }
            is ClassicDuelPhase.PrivatePass -> Unit
            ClassicDuelPhase.ReadyToRevealResults -> Unit
            ClassicDuelPhase.Adjudication -> Unit
            ClassicDuelPhase.Results -> DuelResults(match, actions, ::player)
            is ClassicDuelPhase.MatchFinished -> DuelFinished(match, phase.winner, actions, ::player)
        }
        }
        }
        }
        val bottomPhase = !showCover && (
            phase is ClassicDuelPhase.PrivateRoleCard || phase is ClassicDuelPhase.AssociationTurn ||
                phase is ClassicDuelPhase.PrivateVote || phase is ClassicDuelPhase.PrivateGuess ||
                phase == ClassicDuelPhase.Results
            )
        if (bottomPhase) {
            if (phase is ClassicDuelPhase.PrivateRoleCard) {
                DuelButton(stringResource(Res.string.duel_hide), enabled = roleRevealed) { actions.hideRole(phase.player) }
            } else if (phase is ClassicDuelPhase.AssociationTurn) {
                DuelButton(stringResource(Res.string.duel_go_to_vote), enabled = canExit, onClick = actions.completeAssociations)
            } else if (phase is ClassicDuelPhase.PrivateVote) {
                val label = if (ClassicDuelGame.completesPrivateTurns(match, phase.player)) Res.string.duel_reveal_results else Res.string.duel_confirm
                DuelButton(stringResource(label), enabled = selected != null) {
                    selected?.let { actions.vote(phase.player, it, guess.trim().ifEmpty { null }) }
                }
            } else if (phase is ClassicDuelPhase.PrivateGuess) {
                DuelButton(stringResource(Res.string.duel_confirm), enabled = guess.isNotBlank()) { actions.guess(phase.player, guess.trim()) }
                DuelButton(stringResource(Res.string.duel_pass)) { actions.guess(phase.player, null) }
            } else if (phase == ClassicDuelPhase.Results) {
                DuelButton(stringResource(Res.string.duel_next_round), onClick = actions.next)
                FrostButton(
                    stringResource(Res.string.duel_change_category),
                    actions.changeCategory,
                    Modifier.fillMaxWidth(),
                    enabled = canExit,
                    fontSize = 15.sp,
                    letterSpacing = 0.sp,
                    subtitle = stringResource(Res.string.home_selected_category, selectedCategorySummary),
                )
            }
            Spacer(Modifier.height(120.dp + homeScreenBottomPadding(homeVerticalPadding) - 14.dp))
        } else if (showCover || phase is ClassicDuelPhase.Handoff) {
            DuelButton(stringResource(Res.string.duel_ready), enabled = active && canExit) {
                if (showCover) {
                    covered = false
                } else if (phase is ClassicDuelPhase.Handoff) {
                    when (phase.purpose) {
                        ClassicDuelHandoffPurpose.ROLE_CARD -> actions.revealRole(phase.player)
                        ClassicDuelHandoffPurpose.PRIVATE_VOTE -> actions.revealVote(phase.player)
                        ClassicDuelHandoffPurpose.PRIVATE_DECISION -> actions.continueDecision(phase.player)
                    }
                }
            }
            Spacer(Modifier.height(120.dp + homeScreenBottomPadding(homeVerticalPadding) - 14.dp))
        } else {
            Spacer(Modifier.height(10.dp))
        }
    }
    }
}

@Composable
private fun DuelHandoffIcon() {
    Canvas(Modifier.size(52.dp).clearAndSetSemantics {}) {
        val accent = Color(0xFF72EFFF)
        val stroke = Stroke(width = 2.dp.toPx())
        drawRoundRect(
            accent, Offset(size.width * .32f, size.height * .08f),
            Size(size.width * .38f, size.height * .64f), CornerRadius(size.width * .06f), style = stroke,
        )
        val hand = Path().apply {
            moveTo(size.width * .08f, size.height * .78f)
            lineTo(size.width * .30f, size.height * .78f)
            lineTo(size.width * .42f, size.height * .63f)
            lineTo(size.width * .70f, size.height * .63f)
            lineTo(size.width * .82f, size.height * .48f)
        }
        drawPath(hand, accent, style = stroke)
    }
}

@Composable
private fun DuelRoleIcon(role: DuelRole, accent: Color) {
    Canvas(Modifier.size(32.dp).clearAndSetSemantics {}) {
        if (role == DuelRole.INNOCENT) {
            val shield = Path().apply {
                moveTo(size.width * .5f, size.height * .05f)
                lineTo(size.width * .88f, size.height * .2f)
                lineTo(size.width * .82f, size.height * .62f)
                quadraticTo(size.width * .72f, size.height * .86f, size.width * .5f, size.height * .96f)
                quadraticTo(size.width * .28f, size.height * .86f, size.width * .18f, size.height * .62f)
                lineTo(size.width * .12f, size.height * .2f)
                close()
            }
            drawPath(shield, accent, style = Stroke(width = 2.dp.toPx()))
        } else {
            drawOval(accent, Offset(size.width * .14f, size.height * .18f), Size(size.width * .72f, size.height * .7f))
            drawRoundRect(
                Color(0xFF203D60), Offset(size.width * .28f, size.height * .36f),
                Size(size.width * .44f, size.height * .2f), CornerRadius(size.width * .1f),
            )
        }
    }
}

@Composable
private fun DuelTitle(text: String) {
    Text(text, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

@Composable
private fun DuelText(text: String) {
    Text(text, color = Color(0xFFBDDAF1), fontSize = 16.sp, textAlign = TextAlign.Center)
}

@Composable
private fun DuelButton(text: String, enabled: Boolean = true, selected: Boolean = false, onClick: () -> Unit) {
    FrostButton(text, onClick, Modifier.fillMaxWidth(), enabled = enabled, selected = selected, fontSize = 15.sp, letterSpacing = 0.sp)
}

@Composable
private fun DuelScore(match: ClassicDuelMatch, player: (DuelSeat) -> String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        DuelSeat.entries.forEach { seat -> DuelText("${player(seat)}  ${match.scores[seat] ?: 0}") }
    }
}

@Composable
private fun DuelResults(match: ClassicDuelMatch, actions: ClassicDuelActions, player: (DuelSeat) -> String) {
    DuelRoundDetails(match, player)
}

@Composable
private fun DuelRoundDetails(match: ClassicDuelMatch, player: (DuelSeat) -> String) {
    val result = ClassicDuelGame.roundResult(match)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        DuelSeat.entries.forEach { seat ->
            Column(
                Modifier.weight(1f).background(
                    if (seat == DuelSeat.FIRST) Color(0xFF282345) else Color(0xFF46253C),
                    RoundedCornerShape(16.dp),
                ).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DuelText(player(seat))
                DuelTitle(result.scoresAfterRound.getValue(seat).toString())
            }
            if (seat == DuelSeat.FIRST) DuelText(stringResource(Res.string.duel_round, result.roundNumber))
        }
    }
    DuelText(stringResource(Res.string.duel_secret_word))
    DuelTitle(result.prompt.secretWord)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DuelSeat.entries.forEach { seat ->
            val role = result.roles[seat]
            val accent = if (role == DuelRole.INNOCENT) Color(0xFF8AE0B2) else Color(0xFFFF9BC4)
            Column(
                Modifier.weight(1f).background(
                    if (role == DuelRole.INNOCENT) Color(0xFF173F35) else Color(0xFF46253C),
                    RoundedCornerShape(16.dp),
                ).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DuelText(player(seat))
                DuelRoleIcon(role, accent)
                DuelText(stringResource(if (role == DuelRole.INNOCENT) Res.string.duel_innocent else Res.string.duel_impostor))
                val points = result.scoreBreakdown.getValue(seat).total
                DuelTitle(if (points > 0) "+$points" else points.toString())
            }
        }
    }
    DuelSeat.entries.forEach { seat ->
        val score = result.scoreBreakdown.getValue(seat)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.duel_points_for_player, player(seat)), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            DuelScoreLine(stringResource(Res.string.duel_recognition_points), score.correctOpponentRole)
            DuelScoreLine(stringResource(Res.string.duel_bluff_points), score.successfulBluff)
            DuelScoreLine(stringResource(Res.string.duel_guess_points), score.correctWordGuess)
            if (score.mutualFalseAssociationPenalty != 0) {
                DuelScoreLine(stringResource(Res.string.duel_penalty_points), score.mutualFalseAssociationPenalty)
            }
            if (seat in result.guesses) {
                DuelText("${stringResource(Res.string.duel_guess_title)}: ${result.guesses[seat] ?: stringResource(Res.string.duel_pass)}")
            }
        }
    }
}

@Composable
private fun DuelScoreLine(label: String, points: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, Modifier.weight(1f), color = Color.White, fontSize = 15.sp)
        Text(if (points > 0) "+$points" else points.toString(), color = if (points > 0) Color(0xFF8AE0B2) else Color(0xFFBDDAF1), fontSize = 15.sp)
    }
}

@Composable
private fun DuelFinished(
    match: ClassicDuelMatch,
    winner: DuelSeat,
    actions: ClassicDuelActions,
    player: (DuelSeat) -> String,
) {
        DuelRoundDetails(match, player)
        Text("🏆", fontSize = 48.sp, modifier = Modifier.clearAndSetSemantics { })
        Text(
            stringResource(Res.string.duel_winner, player(winner)),
            color = Color.White,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        DuelTitle("${match.scores.getValue(DuelSeat.FIRST)} : ${match.scores.getValue(DuelSeat.SECOND)}")
        DuelButton(stringResource(Res.string.duel_rematch), onClick = actions.rematch)
        DuelButton(stringResource(Res.string.duel_home), onClick = actions.exit)
}
