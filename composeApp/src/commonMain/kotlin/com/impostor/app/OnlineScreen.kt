package com.impostor.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.TimeMark
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.impostor.domain.AlwaysFreeCategoryIds
import com.impostor.domain.Category
import com.impostor.domain.online.*
import impostor.composeapp.generated.resources.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.time.TimeSource

private fun Phase.title() = when (this) {
    Phase.INTRO -> Res.string.online_intro
    Phase.REVEAL -> Res.string.online_card
    Phase.FIRST -> Res.string.online_first
    Phase.SECOND -> Res.string.online_second
    Phase.TALK -> Res.string.online_talk
    Phase.VOTE -> Res.string.online_vote
    Phase.EXTRA -> Res.string.online_extra
    Phase.REVOTE -> Res.string.online_revote
    Phase.GUESS -> Res.string.online_guess
    Phase.DONE -> Res.string.online_done
    Phase.ABORTED -> Res.string.online_abort
}

private fun panel() = Modifier.fillMaxWidth().background(glassPanelBrush(), RoundedCornerShape(22.dp))
    .border(1.dp, PanelBorder, RoundedCornerShape(22.dp)).padding(16.dp)

@Composable
private fun Heading(label: String) {
    Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 23.sp, textAlign = TextAlign.Center)
}

@Composable
private fun Field(value: String, hint: String, modifier: Modifier, change: (String) -> Unit, send: (() -> Unit)? = null) {
    OutlinedTextField(value, change, modifier, singleLine = true,
        placeholder = { Text(hint, color = Frost) }, shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White,
            focusedBorderColor = Cyan, unfocusedBorderColor = PanelBorder, cursorColor = Cyan),
        keyboardOptions = KeyboardOptions(imeAction = if (send == null) ImeAction.Done else ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { send?.invoke() }))
}

private fun aliasFormsRegex(alias: String): Regex {
    val forms = when (alias.lowercase()) {
        "maja" -> listOf("Maja", "Mai", "Maję", "Mają", "Maju")
        "kuba" -> listOf("Kuba", "Kuby", "Kubie", "Kubę", "Kubą", "Kubo")
        "iga" -> listOf("Iga", "Igi", "Idze", "Igę", "Igą", "Igo")
        "jan" -> listOf("Jan", "Jana", "Janowi", "Janem", "Janie")
        "olek" -> listOf("Olek", "Olka", "Olkowi", "Olkiem", "Olku")
        "lena" -> listOf("Lena", "Leny", "Lenie", "Lenę", "Leną", "Leno")
        "ola" -> listOf("Ola", "Oli", "Olę", "Olą", "Olu")
        "adam" -> listOf("Adam", "Adama", "Adamowi", "Adamem", "Adamie")
        "tomek" -> listOf("Tomek", "Tomka", "Tomkowi", "Tomkiem", "Tomku")
        "zosia" -> listOf("Zosia", "Zosi", "Zosię", "Zosią", "Zosiu")
        "emil" -> listOf("Emil", "Emila", "Emilowi", "Emilem", "Emilu")
        else -> listOf(alias)
    }.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
    return Regex("(?<![a-zA-Z0-9ąćęłńóśźżĄĆĘŁŃÓŚŹŻ])($forms)(?![a-zA-Z0-9ąćęłńóśźżĄĆĘŁŃÓŚŹŻ])", RegexOption.IGNORE_CASE)
}

@Composable
internal fun OnlineScreen(
    service: OnlineSessionRepository,
    nickname: String,
    locale: String = "pl",
    selectedCategories: Set<String>,
    foreground: Boolean,
    premiumUnlocked: Boolean = false,
    onGameStarted: () -> Unit = {},
    onReportError: (String) -> Unit = {},
    onOpenPremium: () -> Unit = {},
    onBack: () -> Unit,
) {
    var game by remember { mutableStateOf<View?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf<Request?>(null) }
    var received by remember { mutableStateOf(TimeSource.Monotonic.markNow()) }
    var introStart by remember { mutableStateOf<TimeMark?>(null) }
    var introSchedule by remember { mutableStateOf(randomJoinSchedule()) }
    var peek by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var reportSentForId by remember { mutableStateOf<String?>(null) }
    var reportFailed by remember { mutableStateOf(false) }
    var pendingStart by remember { mutableStateOf<Request?>(null) }
    var draft by remember(game?.phase, game?.turn) { mutableStateOf("") }
    var sendingMessage by remember(game?.id) { mutableStateOf<String?>(null) }
    var sendingSlot by remember(game?.id) { mutableStateOf(-1) }
    var queuedVote by remember(game?.id, game?.phase) { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    fun request(op: Op, text: String = "", target: Int = -1) = Request(op, id = game?.id.orEmpty(),
        cast = op == Op.START,
        adult = op == Op.START, flirt = op == Op.START,
        innuendo = op == Op.START,
        locale = locale,
        nickname = if (op == Op.START) nickname.trim() else "",
        revision = game?.revision ?: 0, text = text, target = target,
        categories = if (op == Op.START) selectedCategories else emptySet())
    fun submit(r: Request, exitAfter: Boolean = false) {
        if (busy) return
        busy = true
        error = null
        retry = null
        scope.launch {
            try {
                val result = service.execute(r)
                error = result.error ?: if (r.op == Op.START && result.view == null) "unavailable" else null
                if (result.view?.phase == Phase.INTRO) pendingStart = null
                if (r.op == Op.START && result.error == null && result.view != null) onGameStarted()
                if (error in listOf("busy","conflict","unavailable","identity") ||
                    (r.op == Op.START && error == "invalid")) {
                    retry = r
                } else {
                    if (result.view != null || result.error == null || result.error == "expired") {
                        game = result.view
                        received = TimeSource.Monotonic.markNow()
                    }
                    if (result.error == null && r.op == Op.SEND && draft.trim() == r.text) draft = ""
                    if (r.op == Op.SEND && result.error != null && draft.isBlank()) draft = r.text
                    if (r.op == Op.SEND || result.view != null || result.error != null) {
                        sendingMessage = null
                        sendingSlot = -1
                    }
                    if (r.op == Op.QUIT || result.view?.phase?.closed == true) { leaving = false; peek = false }
                    if (r.op == Op.RESUME && (result.view?.phase?.closed != false) && result.error == null) {
                        game = null
                        val startReq = pendingStart ?: request(Op.START).also { pendingStart = it }
                        val startResult = service.execute(startReq)
                        error = startResult.error ?: if (startResult.view == null) "unavailable" else null
                        if (error in listOf("busy","conflict","unavailable","identity","invalid")) {
                            retry = startReq
                        } else if (startResult.view != null) {
                            game = startResult.view
                            received = TimeSource.Monotonic.markNow()
                            onGameStarted()
                        }
                    } else if (exitAfter && r.op == Op.QUIT) {
                        onBack()
                    }
                }
            } finally { busy = false }
        }
    }
    LaunchedEffect(foreground) {
        peek = false
        if (foreground && (game == null || game?.phase?.closed == false) && !busy) submit(request(Op.RESUME))
    }
    val v = game
    val inJoining = (v == null && busy) || v?.phase == Phase.INTRO
    LaunchedEffect(inJoining, v?.id) {
        if (inJoining) {
            if (introStart == null) {
                introStart = TimeSource.Monotonic.markNow()
                introSchedule = randomJoinSchedule()
            }
        } else {
            introStart = null
        }
    }
    LaunchedEffect(v, received, busy, foreground, retry, introSchedule, queuedVote) {
        if (v != null && !v.phase.closed && !busy && foreground && retry == null) {
            val pendingTarget = queuedVote
            if (pendingTarget != null && v.phase.ballot && !v.voted) {
                queuedVote = null
                submit(request(Op.VOTE, target = pendingTarget))
                return@LaunchedEffect
            }
            val serverWait = (v.wakeMs - received.elapsedNow().inWholeMilliseconds).coerceAtLeast(50)
            val introWait = if (v.phase == Phase.INTRO) {
                val started = introStart ?: received
                (introSchedule.totalMs - started.elapsedNow().inWholeMilliseconds).coerceAtLeast(50)
            } else 0L
            delay(maxOf(serverWait, introWait))
            submit(request(Op.STEP))
        }
    }
    LaunchedEffect(retry, foreground) {
        if (foreground && error in listOf("busy","conflict")) {
            delay(600)
            if (!busy) submit(request(Op.RESUME))
        }
    }
    LaunchedEffect(error, premiumUnlocked) {
        if (!premiumUnlocked && error in listOf("limit", "category")) {
            onOpenPremium()
        }
    }
    fun back() {
        when {
            peek -> peek = false
            leaving -> leaving = false
            v == null -> if (!busy) onBack()
            v.phase.closed -> submit(request(Op.QUIT), exitAfter = true)
            else -> leaving = true
        }
    }
    PlatformBackHandler(enabled = foreground, onBack = ::back)
    if (!foreground) return
    CompositionLocalProvider(LocalContentColor provides Frost) {
        BoxWithConstraints(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
            var remaining by remember(v?.id, received) { mutableStateOf(v?.remainingMs ?: 0L) }
            LaunchedEffect(v?.id, received) {
                val initial = v?.remainingMs ?: 0L
                remaining = initial
                while (remaining > 0) {
                    delay(200)
                    remaining = (initial - received.elapsedNow().inWholeMilliseconds).coerceAtLeast(0)
                }
            }
            val reserveFooter = v?.phase == Phase.REVEAL && !hasTwoPanes(maxWidth.value - 48f,
                minPaneWidth = 280f, horizontalGaps = 24f) && maxHeight >= 420.dp
            val bottomInset = if (!reserveFooter) 16.dp else if (maxHeight < 740.dp) 8.dp else 20.dp
            Column(Modifier.widthIn(max = 600.dp).fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomInset),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.fillMaxWidth().height(4.dp)) { if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Cyan) }
                error?.let { code ->
                    Text(stringResource(when (code) {
                        "invalid" -> if (v == null) Res.string.online_network else Res.string.online_invalid
                        "category" -> Res.string.online_category
                        "limit" -> Res.string.online_limit
                        "expired" -> Res.string.online_expired
                        "stale" -> Res.string.online_changed
                        "busy","conflict" -> Res.string.online_closing
                        else -> Res.string.online_network
                    }), color = PremiumGold)
                    retry?.let { pending -> FrostButton(stringResource(Res.string.online_retry), { submit(pending) }, Modifier.fillMaxWidth(), enabled = !busy) }
                }
                if (inJoining) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(Res.string.online_intro), Modifier.weight(1f), color = Cyan,
                            fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        if (v != null) FrostCloseButton(::back)
                    }
                    val opponents = v?.seats?.filterIndexed { i, _ -> i != v.me }
                        ?.map { "${it.avatar} ${it.alias}" }.orEmpty()
                    JoiningPlayers(opponents, introStart ?: received, introSchedule, Modifier.weight(1f))
                } else if (v == null) {
                    Spacer(Modifier.weight(1f))
                    FrostButton(stringResource(Res.string.online_back), ::back, Modifier.fillMaxWidth())
                } else {
                    val nick = nickname.trim().ifBlank { stringResource(Res.string.online_player) }
                    val labels = v.seats.mapIndexed { i, s -> s.avatar + " " + if (i == v.me) nick else s.alias }
                    val display = remember(v, nick) {
                        val alias = aliasFormsRegex(v.seats[v.me].alias)
                        fun local(text: String) = alias.replace(text) { nick }
                        v.copy(lines = v.lines.map { if (it.seat == v.me) it else it.copy(text = local(it.text)) },
                            result = v.result?.let { result ->
                                result.copy(votes = result.votes.map { it.copy(reason = local(it.reason)) })
                            })
                    }
                    val phase = v.phase
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        AnimatedContent(phase, Modifier.weight(1f)) { Text(stringResource(it.title()), color = Cyan, fontWeight = FontWeight.Bold,
                            fontSize = if (it.chat) 24.sp else 18.sp, lineHeight = 26.sp) }
                        if (!phase.closed) {
                            Countdown(remaining)
                            if (phase != Phase.REVEAL)
                                TextButton({ peek = !peek }) { Text(stringResource(Res.string.online_card),color = Frost) }
                            FrostCloseButton(::back)
                        }
                    }
                    when {
                        phase.closed -> {
                            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                if (phase == Phase.ABORTED) {
                                    val reported = reportSentForId == v.id
                                    Column(panel(), verticalArrangement = Arrangement.spacedBy(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(stringResource(Res.string.online_abort_info), color = Color.White, textAlign = TextAlign.Center)
                                        if (v.abortCode.isNotBlank()) {
                                            Text(v.abortCode, color = Frost.copy(alpha = .75f), fontSize = 12.sp)
                                        }
                                        if (reportFailed && !reported) {
                                            Text(stringResource(Res.string.online_report_failed), color = PremiumGold,
                                                fontSize = 13.sp, textAlign = TextAlign.Center)
                                        }
                                        FrostButton(
                                            text = stringResource(if (reported) Res.string.online_report_sent else Res.string.online_report_error),
                                            onClick = {
                                                if (busy || reported) return@FrostButton
                                                busy = true
                                                reportFailed = false
                                                scope.launch {
                                                    try {
                                                        val info = "locale=$locale rev=${v.revision} lines=${v.lines.size}"
                                                        val res = service.execute(request(Op.REPORT, text = info))
                                                        onReportError(v.abortCode.ifBlank { "aborted" })
                                                        if (res.error == null) reportSentForId = v.id else reportFailed = true
                                                    } finally { busy = false }
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            style = if (reported) FrostButtonStyle.Subtle else FrostButtonStyle.Primary,
                                            enabled = !busy && !reported,
                                        )
                                    }
                                }
                                display.result?.let { OutcomePanel(it,v.me,labels) }
                                v.left?.let { Text(stringResource(Res.string.online_left) + " • $it") }
                            }
                            FrostButton(
                                stringResource(Res.string.online_again),
                                { submit(request(Op.START)) },
                                Modifier.fillMaxWidth(),
                                style = FrostButtonStyle.Primary,
                                enabled = !busy && v.left != 0,
                            )
                            FrostButton(stringResource(Res.string.online_back), ::back, Modifier.fillMaxWidth(), enabled = !busy)
                        }
                        phase == Phase.REVEAL || peek -> key(v.id,phase) {
                            var revealed by remember { mutableStateOf(false) }
                            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text(stringResource(Res.string.online_hold))
                                DuelThawCard(v.id,foreground,stringResource(Res.string.online_hold),300.dp,{ revealed = true }) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(v.category, color = Cyan)
                                        Heading(v.myWord ?: stringResource(Res.string.online_spy))
                                    }
                                }
                            }
                            FrostButton(stringResource(if (peek) Res.string.online_back else Res.string.online_ready),
                                { if (peek) peek = false else submit(request(Op.READY)) }, Modifier.fillMaxWidth(), style = FrostButtonStyle.Primary, enabled = peek || (revealed && !busy))
                            if (reserveFooter) RevealFooterSpace(8.dp)
                        }
                        else -> {
                            OnlineChat(display, labels, draft, { draft = it }, sendingMessage, sendingSlot, queuedVote != null, busy,
                                {
                                    val trimmed = draft.trim()
                                    if (trimmed.isNotEmpty()) {
                                        sendingSlot = display.lines.size
                                        sendingMessage = trimmed
                                        draft = ""
                                    }
                                    submit(request(Op.SEND, trimmed))
                                }, { target ->
                                    if (busy) queuedVote = target else submit(request(Op.VOTE, target = target))
                                },
                                { submit(request(Op.GUESS,it)) })
                        }
                    }
                }
            }
            val showGuessPopup = v != null && !inJoining && !peek && v.phase == Phase.GUESS && v.turn == v.me
            AnimatedVisibility(
                visible = showGuessPopup,
                enter = fadeIn(tween(220)) + scaleIn(tween(260), initialScale = 0.92f),
                exit = fadeOut(tween(180)),
                modifier = Modifier.fillMaxSize(),
            ) {
                val activeView = v ?: return@AnimatedVisibility
                ImpostorGuessOverlay(
                    matchId = activeView.id,
                    category = activeView.category,
                    remainingMs = remaining,
                    busy = busy,
                    onSkip = { submit(request(Op.SEND, "")) },
                    onConfirm = { answer -> submit(request(Op.SEND, answer)) },
                )
            }
        }
        if (leaving && v != null && !v.phase.closed) AlertDialog(
            onDismissRequest = { leaving = false }, containerColor = Navy,
            title = { Text(stringResource(Res.string.online_quit),color = Color.White) },
            confirmButton = { TextButton({ leaving = false; submit(request(Op.QUIT), exitAfter = true) },enabled = !busy) {
                Text(stringResource(Res.string.online_leave),color = PremiumGold) } },
            dismissButton = { TextButton({ leaving = false }) { Text(stringResource(Res.string.online_continue),color = Cyan) } })
    }
}

private fun activeTypingSeat(v: View, busy: Boolean, draftBlank: Boolean): Int? {
    val phase = v.phase
    if (phase.clue) return v.turn?.takeIf { it != v.me }
    if (!phase.chat || !busy || !draftBlank) return null
    val bots = v.seats.indices.filter { it != v.me }
    if (bots.isEmpty()) return null
    val phaseLines = v.lines.filter { it.phase == phase }
    val lastLine = phaseLines.lastOrNull()
    if (lastLine != null) {
        val mentioned = bots.firstOrNull { seat ->
            seat != lastLine.seat && lastLine.text.contains(v.seats[seat].alias, ignoreCase = true)
        }
        if (mentioned != null) return mentioned
    }
    val lastBot = phaseLines.lastOrNull { it.seat != v.me }?.seat
    return bots.firstOrNull { seat -> phaseLines.none { it.seat == seat } }
        ?: bots.firstOrNull { it != lastBot }
        ?: bots.first()
}

@Composable
private fun ColumnScope.OnlineChat(v: View, labels: List<String>, draft: String, edit: (String) -> Unit,
                                   sendingMessage: String?, sendingSlot: Int, voteQueued: Boolean, busy: Boolean, send: () -> Unit, vote: (Int) -> Unit, guess: (String) -> Unit) {
    val phase = v.phase
    val list = rememberLazyListState()
    val typingSeat = activeTypingSeat(v, busy, draft.isBlank() && sendingMessage == null)
    var writing by remember(v.id, phase, v.turn) { mutableStateOf(false) }
    val ownTyping = writing && draft.isNotBlank() && sendingMessage == null && (phase.chat || phase.clue)
    val animatedKeys = remember(v.id) { mutableSetOf<String>() }
    var sendPulse by remember { mutableStateOf(0) }
    val sendScale = remember { Animatable(1f) }
    LaunchedEffect(sendPulse) {
        if (sendPulse > 0) {
            sendScale.snapTo(0.88f)
            sendScale.animateTo(1f, tween(160, easing = FastOutSlowInEasing))
        }
    }
    LaunchedEffect(draft, writing) {
        if (writing) {
            delay(1000)
            writing = false
        }
    }
    fun sendDraft() {
        writing = false
        sendPulse++
        send()
    }
    val hasPending = !sendingMessage.isNullOrBlank() && sendingSlot == v.lines.size
    val lastIndex = v.lines.lastIndex + (if (hasPending) 1 else 0) + (if (typingSeat != null) 1 else 0) + (if (ownTyping) 1 else 0)
    LaunchedEffect(v.lines.size, hasPending, ownTyping, typingSeat) {
        val nearBottom = (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: Int.MAX_VALUE) >= v.lines.size - 2
        if (lastIndex >= 0 && (ownTyping || hasPending || nearBottom)) list.animateScrollToItem(lastIndex)
    }
    val colors = listOf(Cyan, Color(0xFFD1B8FF), Color(0xFF9EF2D1))
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(v.lines, key = { index, line -> "${v.id}-$index-${line.seat}" }) { index, line ->
            val itemKey = "${v.id}-$index-${line.seat}"
            Column(Modifier.fillMaxWidth()) {
                if (v.lines.getOrNull(index - 1)?.phase != line.phase)
                    Text(stringResource(line.phase.title()), Modifier.fillMaxWidth().padding(6.dp), textAlign = TextAlign.Center, fontSize = 12.sp)
                ChatMessageBubble(
                    itemKey = itemKey,
                    animatedKeys = animatedKeys,
                    sender = labels[line.seat],
                    text = line.text.ifEmpty { stringResource(Res.string.online_pass) },
                    color = colors[line.seat],
                    isMine = line.seat == v.me,
                )
            }
        }
        if (hasPending) {
            val pendingKey = "${v.id}-$sendingSlot-${v.me}"
            item(key = pendingKey) {
                Column(Modifier.fillMaxWidth()) {
                    if (v.lines.lastOrNull()?.phase != phase)
                        Text(stringResource(phase.title()), Modifier.fillMaxWidth().padding(6.dp), textAlign = TextAlign.Center, fontSize = 12.sp)
                    ChatMessageBubble(
                        itemKey = pendingKey,
                        animatedKeys = animatedKeys,
                        sender = labels[v.me],
                        text = sendingMessage.orEmpty(),
                        color = colors[v.me],
                        isMine = true,
                    )
                }
            }
        }
        if (typingSeat != null) item(key = "typing-$typingSeat") {
            TypingBubble(labels[typingSeat], colors[typingSeat])
        }
        if (ownTyping) item(key = "own-typing") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                TypingBubble(null, colors[v.me], dotsOnly = true)
            }
        }
    }
    if (phase.ballot) {
        if (v.voted || voteQueued) Text(stringResource(Res.string.online_voted)) else {
            var choice by remember(phase) { mutableStateOf(-1) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                labels.forEachIndexed { i, name -> if (i != v.me)
                    FrostButton(name, { choice = i }, Modifier.weight(1f), selected = choice == i) }
            }
            FrostButton(
                stringResource(Res.string.online_confirm),
                { if (choice >= 0) vote(choice) },
                Modifier.fillMaxWidth(),
                style = FrostButtonStyle.Primary,
                enabled = choice >= 0,
            )
        }
    } else {
        val turn = v.turn
        if (turn == null || turn == v.me) {
            if (phase.chat && v.myWord == null) {
                var guessing by remember(v.id, phase) { mutableStateOf(false) }
                if (guessing) {
                    var answer by remember { mutableStateOf("") }
                    Text(stringResource(Res.string.guess_risk), color = PremiumGold, textAlign = TextAlign.Center)
                    Field(answer, stringResource(Res.string.online_secret), Modifier.fillMaxWidth(),
                        { answer = it.take(160) })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton({ guessing = false }) { Text(stringResource(Res.string.online_back), color = Frost) }
                        FrostButton(stringResource(Res.string.guess_now), { guess(answer.trim()) },
                            Modifier.weight(1f), style = FrostButtonStyle.Primary, enabled = !busy && answer.isNotBlank())
                    }
                    return
                }
                TextButton({ writing = false; guessing = true }) { Text(stringResource(Res.string.guess_now), color = PremiumGold) }
            }
            if (phase == Phase.GUESS) return
            val words = draft.trim().split(Regex("\\s+")).count { it.isNotBlank() }
            val valid = !busy && words > 0 && (!phase.clue || words <= 3)
            if (phase.clue) Text(stringResource(Res.string.online_turn)+" • $words/3",color = Cyan)
            Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
                Field(draft,stringResource(when {
                    phase.clue -> Res.string.online_clue
                    phase.chat -> Res.string.online_message
                    else -> Res.string.online_secret
                }),Modifier.weight(1f),{ input ->
                    val next = input.take(if (phase.clue) 48 else 160)
                    writing = next.isNotBlank() && next != draft
                    edit(next)
                },{ if (valid) sendDraft() })
                TextButton(
                    onClick = ::sendDraft,
                    enabled = valid,
                    modifier = Modifier.graphicsLayer {
                        scaleX = sendScale.value
                        scaleY = sendScale.value
                    },
                ) { Text(stringResource(Res.string.online_send), color = if (valid) Cyan else Frost.copy(.5f)) }
            }
        }
    }
}

@Composable
private fun ImpostorGuessOverlay(
    matchId: String,
    category: String,
    remainingMs: Long,
    busy: Boolean,
    onSkip: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var answer by remember(matchId) { mutableStateOf("") }
    val trimmed = answer.trim()
    val canConfirm = !busy && trimmed.isNotEmpty()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink.copy(alpha = 0.78f))
            .clickable(enabled = false, onClick = {})
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .background(Navy.copy(alpha = 0.96f), RoundedCornerShape(26.dp))
                .border(1.5.dp, PremiumGold.copy(alpha = 0.55f), RoundedCornerShape(26.dp))
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = category,
                    color = Cyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .background(Cyan.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                )
                Spacer(Modifier.width(10.dp))
                Countdown(remainingMs)
            }
            Text(
                text = stringResource(Res.string.online_guess_title),
                color = PremiumGold,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(Res.string.online_guess_subtitle),
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(Res.string.guess_risk),
                color = Frost.copy(alpha = 0.8f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            Field(
                value = answer,
                hint = stringResource(Res.string.online_secret),
                modifier = Modifier.fillMaxWidth(),
                change = { answer = it.take(160) },
                send = { if (canConfirm) onConfirm(trimmed) },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FrostButton(
                    text = stringResource(Res.string.online_guess_skip),
                    onClick = onSkip,
                    modifier = Modifier.weight(1f),
                    style = FrostButtonStyle.Subtle,
                    enabled = !busy,
                )
                FrostButton(
                    text = stringResource(Res.string.online_guess_ok),
                    onClick = { onConfirm(trimmed) },
                    modifier = Modifier.weight(1f),
                    style = FrostButtonStyle.Primary,
                    enabled = canConfirm,
                )
            }
        }
    }
}

@Composable
private fun OutcomePanel(outcome: Outcome, me: Int, labels: List<String>) {
    Heading(stringResource(if ((me == outcome.spy) == outcome.spyWon) Res.string.online_win else Res.string.online_lose))
    val points = outcome.pointsFor(me)
    val reason = when {
        points == 1 -> Res.string.points_vote
        points == 2 && outcome.guess != null -> Res.string.points_guess
        points == 2 -> Res.string.points_hidden
        else -> null
    }
    Column(panel(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(Res.string.points_result, points), color = if (points > 0) PremiumGold else Frost,
            fontWeight = FontWeight.Bold, fontSize = 28.sp)
        if (reason != null) Text(stringResource(reason), color = Frost)
    }
    Text(stringResource(if (outcome.spyWon) Res.string.online_spies else Res.string.online_civs),color = Cyan)
    Text(stringResource(Res.string.online_secret)+" • "+outcome.word)
    Text(stringResource(Res.string.online_answer)+" • "+(outcome.guess ?: stringResource(Res.string.online_skip)))
    labels.forEachIndexed { i,label ->
        Column(panel(),verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label+"  ·  "+stringResource(if (i == outcome.spy) Res.string.online_spy else Res.string.online_civil),
                color = if (i == outcome.spy) PremiumGold else Cyan)
            outcome.reactions.getOrNull(i)?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = Frost, fontSize = 14.sp)
            }
            for (p in listOf(Phase.VOTE,Phase.REVOTE)) {
                if (p == Phase.REVOTE && outcome.votes.none { it.phase == p }) continue
                val ballot = outcome.votes.find { it.phase == p && it.seat == i }
                Text((if (p == Phase.VOTE) "1" else "2")+" → "+(ballot?.let { labels[it.target] } ?: stringResource(Res.string.online_no_vote)))
                if (ballot != null && ballot.reason.isNotBlank()) Text(ballot.reason,fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun cycle(duration: Int): State<Float> = rememberInfiniteTransition().animateFloat(
    0f, 1f, infiniteRepeatable(tween(duration, easing = LinearEasing))
)

@Composable
private fun Countdown(ms: Long) {
    val urgent = ms <= 10_000
    val pulse = if (urgent && ms > 0) cycle(900) else null
    Text("${(ms + 999) / 1000} s", Modifier.padding(horizontal = 6.dp).graphicsLayer {
        val scale = 1f + .09f * kotlin.math.sin((pulse?.value ?: 0f) * 3.141593f)
        scaleX = scale
        scaleY = scale
    }, color = if (urgent) Color(0xFFFF596B) else Color.White,
        fontSize = 24.sp, fontWeight = FontWeight.Bold)
}

internal data class JoinSchedule(val opponentAppearAtMs: List<Long>, val totalMs: Long) {
    fun joinedCount(elapsedMs: Long): Int = opponentAppearAtMs.count { elapsedMs >= it }
}

private val FIRST_BOT_RANGE_MS = 1_000L..4_000L
private val SECOND_BOT_DELTA_RANGE_MS = 1_000L..3_000L
private const val JOIN_READY_HOLD_MS = 1_000L
private const val JOIN_REVEAL_MS = 420f
private val joinEasing = CubicBezierEasing(.22f, 1f, .36f, 1f)

internal fun randomJoinSchedule(random: kotlin.random.Random = kotlin.random.Random.Default): JoinSchedule {
    val first = random.nextLong(FIRST_BOT_RANGE_MS.first, FIRST_BOT_RANGE_MS.last + 1)
    val second = first + random.nextLong(SECOND_BOT_DELTA_RANGE_MS.first, SECOND_BOT_DELTA_RANGE_MS.last + 1)
    return JoinSchedule(listOf(first, second), second + JOIN_READY_HOLD_MS)
}

@Composable
private fun JoiningPlayers(opponents: List<String>, startedAt: TimeMark, schedule: JoinSchedule, modifier: Modifier) {
    var elapsedMs by remember(startedAt) { mutableStateOf(0L) }
    LaunchedEffect(startedAt) {
        while (true) {
            withFrameNanos {
                elapsedMs = startedAt.elapsedNow().inWholeMilliseconds.coerceAtLeast(0L)
            }
        }
    }
    val joined = schedule.joinedCount(elapsedMs).coerceAtMost(opponents.size)
    val allJoined = joined >= schedule.opponentAppearAtMs.size
    val spinFast by cycle(1400)
    val spinSlow by cycle(2400)
    val pulse by cycle(1600)
    val spinnerAlpha by animateFloatAsState(
        targetValue = if (allJoined) 0f else 1f,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
    )
    val lockProgress by animateFloatAsState(
        targetValue = if (allJoined) 1f else 0f,
        animationSpec = tween(520, easing = FastOutSlowInEasing),
    )
    val slotProgress = schedule.opponentAppearAtMs.mapIndexed { index, appearAt ->
        if (index >= opponents.size || elapsedMs < appearAt) 0f
        else joinEasing.transform(((elapsedMs - appearAt) / JOIN_REVEAL_MS).coerceIn(0f, 1f))
    }
    val rippleProgress = schedule.opponentAppearAtMs.mapIndexed { index, appearAt ->
        if (index >= opponents.size || elapsedMs < appearAt) 0f
        else ((elapsedMs - appearAt) / 900f).coerceIn(0f, 1f)
    }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val diameter = (maxHeight - 210.dp).coerceIn(148.dp, 240.dp).coerceAtMost(maxWidth)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val c = center
                    val outerRadius = size.minDimension * 0.42f
                    val innerRadius = size.minDimension * 0.30f
                    val breathe = 0.5f + 0.5f * sin(pulse * 2f * PI.toFloat())

                    // Ambient cyan glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Cyan.copy(alpha = 0.14f + 0.08f * breathe + 0.06f * lockProgress),
                                Cyan.copy(alpha = 0.03f),
                                Color.Transparent,
                            ),
                            center = c,
                            radius = size.minDimension * 0.50f,
                        ),
                        radius = size.minDimension * 0.50f,
                        center = c,
                    )

                    // Base orbit tracks
                    drawCircle(
                        color = Frost.copy(alpha = 0.16f + 0.14f * lockProgress),
                        radius = outerRadius,
                        center = c,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawCircle(
                        color = Frost.copy(alpha = 0.10f),
                        radius = innerRadius,
                        center = c,
                        style = Stroke(width = 1.5.dp.toPx()),
                    )

                    // Spinning search arcs while waiting for players
                    if (spinnerAlpha > 0.01f) {
                        val outerTopLeft = Offset(c.x - outerRadius, c.y - outerRadius)
                        val outerSize = Size(outerRadius * 2f, outerRadius * 2f)
                        drawArc(
                            color = Cyan.copy(alpha = 0.92f * spinnerAlpha),
                            startAngle = spinFast * 360f - 90f,
                            sweepAngle = 115f,
                            useCenter = false,
                            topLeft = outerTopLeft,
                            size = outerSize,
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = Frost.copy(alpha = 0.38f * spinnerAlpha),
                            startAngle = spinFast * 360f + 90f,
                            sweepAngle = 55f,
                            useCenter = false,
                            topLeft = outerTopLeft,
                            size = outerSize,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                        )

                        val innerTopLeft = Offset(c.x - innerRadius, c.y - innerRadius)
                        val innerSize = Size(innerRadius * 2f, innerRadius * 2f)
                        drawArc(
                            color = Color(0xFFD1B8FF).copy(alpha = 0.65f * spinnerAlpha),
                            startAngle = -spinSlow * 360f,
                            sweepAngle = 80f,
                            useCenter = false,
                            topLeft = innerTopLeft,
                            size = innerSize,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }

                    // Complete glowing ring once all 3 players are ready
                    if (lockProgress > 0.01f) {
                        drawCircle(
                            color = Cyan.copy(alpha = 0.72f * lockProgress),
                            radius = outerRadius,
                            center = c,
                            style = Stroke(width = 3.5.dp.toPx()),
                        )
                    }

                    // 3 seat nodes positioned at 120° intervals (top = you, bottom-right = #2, bottom-left = #3)
                    val angles = listOf(-90f, 30f, 150f)
                    val nodeColors = listOf(Cyan, Color(0xFFD1B8FF), Color(0xFF9EF2D1))
                    val positions = angles.map { deg ->
                        val rad = deg * PI.toFloat() / 180f
                        Offset(c.x + outerRadius * cos(rad), c.y + outerRadius * sin(rad))
                    }

                    // Connecting lines between joined players
                    val lineAlpha1 = slotProgress[0] * 0.45f
                    if (lineAlpha1 > 0.01f) {
                        drawLine(Cyan.copy(alpha = lineAlpha1), positions[0], positions[1], 1.5.dp.toPx())
                    }
                    val lineAlpha2 = slotProgress[1] * 0.45f
                    if (lineAlpha2 > 0.01f) {
                        drawLine(Cyan.copy(alpha = lineAlpha2), positions[0], positions[2], 1.5.dp.toPx())
                        drawLine(Cyan.copy(alpha = lineAlpha2), positions[1], positions[2], 1.5.dp.toPx())
                    }

                    positions.forEachIndexed { seatIdx, pos ->
                        val activeProgress = if (seatIdx == 0) 1f else slotProgress[seatIdx - 1]
                        val nodeColor = nodeColors[seatIdx]
                        if (seatIdx > 0) {
                            val r = rippleProgress[seatIdx - 1]
                            if (r in 0.001f..0.999f) {
                                drawCircle(
                                    color = nodeColor.copy(alpha = (1f - r) * 0.65f),
                                    radius = 8.dp.toPx() + 20.dp.toPx() * r,
                                    center = pos,
                                    style = Stroke(width = 2.dp.toPx()),
                                )
                            }
                        }
                        if (activeProgress > 0.01f) {
                            drawCircle(
                                color = nodeColor.copy(alpha = 0.28f * activeProgress),
                                radius = (13.dp.toPx() + 2.dp.toPx() * breathe) * activeProgress,
                                center = pos,
                            )
                            drawCircle(
                                color = nodeColor.copy(alpha = activeProgress),
                                radius = 7.dp.toPx() * (0.6f + 0.4f * activeProgress),
                                center = pos,
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.9f * activeProgress),
                                radius = 2.5.dp.toPx() * activeProgress,
                                center = pos,
                            )
                        } else {
                            drawCircle(
                                color = Navy,
                                radius = 6.dp.toPx(),
                                center = pos,
                            )
                            drawCircle(
                                color = Frost.copy(alpha = 0.25f + 0.2f * breathe),
                                radius = 6.dp.toPx(),
                                center = pos,
                                style = Stroke(width = 1.5.dp.toPx()),
                            )
                        }
                    }
                }
                Text(
                    "${joined + 1} / 3",
                    color = if (allJoined) Cyan else Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(16.dp))
            schedule.opponentAppearAtMs.forEachIndexed { index, _ ->
                Box(Modifier.fillMaxWidth().height(76.dp), contentAlignment = Alignment.Center) {
                    val progress = slotProgress[index]
                    if (progress > 0f && index < opponents.size) {
                        val label = opponents[index]
                        Row(
                            Modifier.graphicsLayer {
                                alpha = progress
                                translationY = (1f - progress) * 24f
                                val scale = 0.95f + 0.05f * progress
                                scaleX = scale
                                scaleY = scale
                            }.then(panel()),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(label, Modifier.weight(1f), fontSize = 21.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("✓", color = Cyan, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Box(
                            Modifier.fillMaxWidth().height(58.dp)
                                .background(Navy.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                                .border(1.dp, PanelBorder.copy(alpha = 0.22f), RoundedCornerShape(22.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("…", color = Frost.copy(alpha = 0.45f), fontSize = 20.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    itemKey: String,
    animatedKeys: MutableSet<String>,
    sender: String,
    text: String,
    color: Color,
    isMine: Boolean,
) {
    val alreadyShown = remember(itemKey) { !animatedKeys.add(itemKey) }
    val appear = remember(itemKey) { Animatable(if (alreadyShown) 1f else 0f) }
    LaunchedEffect(itemKey) {
        if (!alreadyShown) {
            appear.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
        }
    }
    val progress = appear.value
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = progress
                translationY = (1f - progress) * 10.dp.toPx()
                val s = 0.96f + 0.04f * progress
                scaleX = s
                scaleY = s
            },
        contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(.85f)
                .background(color.copy(alpha = .12f), RoundedCornerShape(18.dp))
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(sender, color = color, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            Text(text, color = Color.White, fontSize = 16.5.sp, lineHeight = 22.sp)
        }
    }
}

@Composable
private fun TypingBubble(name: String?, color: Color, dotsOnly: Boolean = false) {
    val progress by cycle(1100)
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
    }
    val typingLabel = stringResource(Res.string.online_typing)
    val labelText = if (name.isNullOrBlank()) typingLabel else "$name $typingLabel"
    Row(
        Modifier
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 8.dp.toPx()
            }
            .background(color.copy(.14f), RoundedCornerShape(18.dp))
            .padding(horizontal = 13.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!dotsOnly) Text(labelText, color = color, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
        repeat(3) { index ->
            Spacer(Modifier.size(6.dp).graphicsLayer {
                val t = (progress - .14f * index).coerceIn(0f, .4f)
                translationY = -5.dp.toPx() * kotlin.math.sin(t * 7.853982f)
            }.background(color, RoundedCornerShape(50)))
        }
    }
}

@Composable
internal fun OnlineRankings(service: OnlineSessionRepository) {
    Text(stringResource(Res.string.rank_title), color = PremiumGold, fontWeight = FontWeight.Bold)
    Row(Modifier.fillMaxWidth().drawBehind {
        drawLine(Frost.copy(.22f), Offset(center.x, 0f), Offset(center.x, size.height), 1.dp.toPx())
    }, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Board(service, true)
        Board(service, false)
    }
}

@Composable
private fun RowScope.Board(service: OnlineSessionRepository, weekly: Boolean) {
    val rows = remember(service) { mutableStateListOf<Standing>() }
    var cursor by remember(service) { mutableStateOf("") }
    var more by remember(service) { mutableStateOf(true) }
    var failed by remember(service) { mutableStateOf(false) }
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(if (weekly) Res.string.rank_week else Res.string.rank_all),
            Modifier.height(26.dp), fontSize = 14.sp, color = Cyan, fontWeight = FontWeight.Bold)
        val rowHeight = 36.dp
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = rowHeight * 3),
            horizontalAlignment = Alignment.CenterHorizontally) {
            itemsIndexed(rows) { index, row ->
                Row(Modifier.fillMaxWidth().height(rowHeight), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("${index + 1}.", color = if (index < 3) PremiumGold else Frost, fontSize = 12.sp)
                    Text(row.nickname, Modifier.weight(1f), color = Color.White, fontSize = 13.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(row.points.toString(), color = Cyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
            if (failed) item {
                TextButton({ failed = false }) { Text(stringResource(Res.string.online_retry), color = Cyan) }
            } else if (more) item {
                LaunchedEffect(cursor) {
                    val page = service.execute(Request(Op.RANKS, weekly = weekly, cursor = cursor)).rankings
                    if (page == null) failed = true else {
                        rows.addAll(page.rows)
                        cursor = page.next
                        more = cursor.isNotEmpty()
                    }
                }
                CircularProgressIndicator(Modifier.size(20.dp), color = Cyan, strokeWidth = 2.dp)
            } else if (rows.isEmpty()) item {
                Text(stringResource(Res.string.rank_empty), color = Frost, fontSize = 12.sp)
            }
        }
    }
}
