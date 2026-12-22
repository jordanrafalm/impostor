package com.impostor.domain.online

import kotlinx.serialization.Serializable
import kotlin.random.Random

const val ONLINE_INTRO_MS = 3_000L

enum class Phase { INTRO, REVEAL, FIRST, SECOND, TALK, VOTE, EXTRA, REVOTE, GUESS, DONE, ABORTED }
val Phase.clue get() = this == Phase.FIRST || this == Phase.SECOND
val Phase.chat get() = this == Phase.TALK || this == Phase.EXTRA
val Phase.ballot get() = this == Phase.VOTE || this == Phase.REVOTE
val Phase.closed get() = this == Phase.DONE || this == Phase.ABORTED

@Serializable data class Seat(val alias: String, val avatar: String)
@Serializable data class Line(val seat: Int, val phase: Phase, val text: String)
@Serializable data class Vote(val seat: Int, val target: Int, val reason: String, val phase: Phase)
@Serializable data class Outcome(val spy: Int, val word: String, val votes: List<Vote>, val guess: String?, val spyWon: Boolean, val reactions: List<String> = emptyList())

fun Outcome.pointsFor(player: Int): Int {
    if (player == spy) return if (spyWon) 2 else 0
    val ballot = if (votes.any { it.phase == Phase.REVOTE }) Phase.REVOTE else Phase.VOTE
    return if (votes.any { it.phase == ballot && it.seat == player && it.target == spy }) 1 else 0
}

@Serializable data class View(
    val id: String, val revision: Int, val phase: Phase, val seats: List<Seat>, val me: Int,
    val category: String, val myWord: String?, val lines: List<Line>, val turn: Int?,
    val voted: Boolean, val remainingMs: Long, val wakeMs: Long, val result: Outcome?,
    val left: Int? = null,
    val cast: Boolean = false, val flirt: Boolean = false, val innuendo: Boolean = false,
    val abortCode: String = "",
)
enum class Op { START, RESUME, STEP, READY, SEND, VOTE, QUIT, RANKS, GUESS, REPORT }
@Serializable data class Request(
    val op: Op, val key: String = Random.nextBytes(16).toHexString(),
    val id: String = "", val revision: Int = 0, val text: String = "", val target: Int = -1,
    val categories: Set<String> = emptySet(), val locale: String = "pl",
    val nickname: String = "", val weekly: Boolean = false, val cursor: String = "",
    val cast: Boolean = false, val rematch: Boolean = false, val adult: Boolean = false,
    val flirt: Boolean = false, val innuendo: Boolean = false, val neutral: Boolean = false,
)
@Serializable data class Standing(val nickname: String, val points: Int)
@Serializable data class Rankings(val rows: List<Standing>, val next: String = "")
@Serializable data class Reply(val view: View? = null, val error: String? = null, val rankings: Rankings? = null)
fun interface OnlineSessionRepository {
    suspend fun execute(request: Request): Reply

    /** True only when both the online profile and its guest identity are gone. */
    suspend fun deleteAccount(): Boolean = false
}

fun normalized(text: String) = text.lowercase().map {
    when (it) {
        'ą','à','á','â','ã','ä','å','ă' -> 'a'
        'ć','ç' -> 'c'
        'ę','è','é','ê','ë' -> 'e'
        'ğ' -> 'g'
        'ì','í','î','ï','ı' -> 'i'
        'ł' -> 'l'
        'ń','ñ' -> 'n'
        'ó','ò','ô','õ','ö' -> 'o'
        'ś','ş','ș' -> 's'
        'ţ','ț' -> 't'
        'ù','ú','û','ü' -> 'u'
        'ý','ÿ' -> 'y'
        'ź','ż' -> 'z'
        else -> it
    }
}.filter { it.isLetterOrDigit() }.joinToString("")

fun secretStem(word: String): String {
    val w = normalized(word)
    return when {
        w.endsWith("ia") && w.length >= 6 -> w.dropLast(2)
        w.length >= 5 && w.last() in "aeio" -> w.dropLast(1)
        else -> w
    }
}

fun leaksSecret(word: String, text: String): Boolean {
    val w = normalized(word)
    val norm = normalized(text)
    if (w in norm || secretStem(word) in norm) return true
    if (w.endsWith("sta") && w.length >= 6 && (w.dropLast(3) + "scie") in norm) return true
    if (w.length == 4 && w.endsWith("a")) {
        val base = w.dropLast(1)
        val tokens = text.lowercase().split(Regex("[^a-z0-9ąćęłńóśźż]+")).map(::normalized)
        if (tokens.any { it in setOf(w, "${base}i", "${base}e", "${base}o", "${base}u") }) return true
    }
    return false
}

fun matchesAnswer(word: String, answer: String, alternatives: Set<String> = emptySet()): Boolean {
    val a = normalized(word)
    val b = normalized(answer)
    if (a == b) return true
    if (a.length < 6 || b in alternatives || kotlin.math.abs(a.length - b.length) > 1) return false
    val i = a.commonPrefixWith(b).length
    return when {
        a.length > b.length -> a.removeRange(i, i + 1) == b
        a.length < b.length -> b.removeRange(i, i + 1) == a
        else -> a.drop(i + 1) == b.drop(i + 1) ||
            (i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i] && a.drop(i + 2) == b.drop(i + 2))
    }
}

/** Private server state. Never return this object through the mobile transport. */
@Serializable
data class Match(
    val id: String, val seats: List<Seat>, val me: Int, val spy: Int, val category: String,
    val word: String, val order: List<Int>, val styles: List<Int>, val deadline: Long,
    val phase: Phase = Phase.INTRO, val revision: Int = 0, val lines: List<Line> = emptyList(),
    val votes: List<Vote> = emptyList(), val guess: String? = null, val spyWon: Boolean = false,
    val lastChat: Long = -10000, val nextBot: Long = 0, val addressed: Int? = null,
    val initiative: List<Int> = emptyList(), val pace: List<Int> = emptyList(),
) {
    val bots get() = seats.indices.filter { it != me }
    val turn: Int? get() = when {
        phase.clue -> order[(lines.count { it.phase == phase } + if (phase == Phase.SECOND) 1 else 0) % 3]
        phase == Phase.GUESS -> spy
        else -> null
    }
    fun voted(i: Int) = votes.any { it.phase == phase && it.seat == i }
    fun speaker(): Int? {
        val spoken = lines.filter { it.phase == phase && it.seat != me }
        return when {
            phase.clue || phase == Phase.GUESS -> turn?.takeIf { it != me }
            phase.ballot -> bots.firstOrNull { !voted(it) }
            phase.chat -> {
                val limit = if (phase == Phase.TALK) 2 else 1
                val eligible = bots.filter { seat ->
                    val count = spoken.count { it.seat == seat }
                    count < limit && (count == 0 || addressed == seat || initiative.isEmpty() ||
                        (lines.lastOrNull()?.seat != seat && lines.size * 37 % 100 < initiative[seat]))
                }.sortedByDescending { initiative.getOrNull(it) ?: 0 }
                val last = spoken.lastOrNull()?.seat
                addressed?.takeIf { it in eligible }
                    ?: eligible.firstOrNull { it != last }
                    ?: eligible.firstOrNull()
            }
            else -> null
        }
    }
    fun view(now: Long): View {
        val end = phase == Phase.DONE
        val wake = if (speaker() != null) minOf(nextBot, deadline) else deadline
        return View(id, revision, phase, seats, me, category, word.takeIf { me != spy && !phase.closed && phase != Phase.INTRO },
            lines, turn, voted(me), (deadline - now).coerceAtLeast(0), (wake - now).coerceAtLeast(0),
            if (end) Outcome(spy, word, votes, guess, spyWon) else null)
    }
    private fun enter(p: Phase, now: Long): Match {
        val duration = when {
            p == Phase.REVEAL -> 60000
            p.clue -> 20000
            p == Phase.TALK -> 45000
            p.closed -> 0
            else -> 15000
        }
        val next = copy(phase = p, deadline = now + duration, addressed = null, revision = revision + 1)
        val wait = if (p.ballot) 0 else pace.getOrNull(next.speaker() ?: -1) ?: 3000
        return next.copy(nextBot = now + wait)
    }
    private fun finish(now: Long, won: Boolean) = enter(Phase.DONE, now).copy(spyWon = won)
    private fun resolve(now: Long): Match {
        val counts = seats.indices.map { i -> votes.count { it.phase == phase && it.target == i } }
        val leaders = seats.indices.filter { counts[it] == counts.max() }
        return when {
            leaders.size != 1 && phase == Phase.VOTE -> enter(Phase.EXTRA, now)
            leaders.singleOrNull() == spy -> enter(Phase.GUESS, now)
            else -> finish(now, true)
        }
    }
    fun expire(now: Long): Match {
        if (phase.closed || now < deadline) return this
        return when {
            phase == Phase.INTRO -> enter(Phase.REVEAL, now)
            phase.clue && turn == me -> clue(me, "", now)
            phase == Phase.TALK -> enter(Phase.VOTE, now)
            phase == Phase.EXTRA -> enter(Phase.REVOTE, now)
            phase.ballot && bots.all(::voted) -> resolve(now)
            phase == Phase.GUESS && spy == me -> finish(now, false)
            else -> abort(now)
        }
    }
    fun abort(now: Long) = enter(Phase.ABORTED, now)
    fun ready(now: Long): Match {
        require(phase == Phase.REVEAL && now < deadline)
        return enter(Phase.FIRST, now)
    }
    private fun clue(i: Int, text: String, now: Long): Match {
        val moved = copy(lines = lines + Line(i, phase, text))
        return moved.enter(when {
            moved.lines.count { it.phase == phase } < 3 -> phase
            phase == Phase.FIRST -> Phase.SECOND
            else -> Phase.TALK
        }, now)
    }
    fun guessDuringDiscussion(raw: String, now: Long, alternatives: Set<String> = emptySet()): Match {
        require(phase.chat && me == spy && now < deadline)
        require(normalized(raw).isNotEmpty()) { "guess" }
        // Reuse final-guess validation without putting the answer in chat or extending the timer.
        return copy(phase = Phase.GUESS).move(me, raw, -1, now, alternatives)
    }

    fun move(i: Int, raw: String, target: Int, now: Long, alternatives: Set<String> = emptySet()): Match {
        require(i in seats.indices && now < deadline && !phase.closed) { "deadline" }
        val text = raw.trim()
        require(text.length <= 160 && text.none { it.isISOControl() || it in '\u202a'..'\u202e' }) { "chars" }
        val key = normalized(text)
        if (phase == Phase.GUESS) {
            require(i == spy && text.none { it in ",;/|" }) { "guess" }
            if (key.isEmpty()) return finish(now, false)
            return finish(now, matchesAnswer(word, text, alternatives)).copy(guess = text)
        }
        require(!leaksSecret(word, text) && !leaksSecret(word, lines.filter { it.seat == i }.joinToString("") { it.text } + text)) { "secret" }
        if (phase.ballot) {
            require(!voted(i) && target in seats.indices && target != i && text.length <= 90) { "ballot" }
            val m = copy(votes = votes + Vote(i, target, if (i == me) "" else text, phase),
                revision = revision + 1, nextBot = now)
            return if (seats.indices.all(m::voted)) m.resolve(now) else m
        }
        require(key.isNotEmpty()) { "empty" }
        if (phase.clue) {
            require(turn == i) { "turn" }
            require(text.length <= 48) { "clue_len" }
            require(text.split(Regex("\\s+")).size <= 3) { "clue_words" }
            require(lines.none { it.phase.clue && normalized(it.text) == key }) { "clue_dup" }
            return clue(i, text, now)
        }
        require(phase.chat) { "phase" }
        if (i == me) {
            require(now - lastChat >= 2000 && lines.count { it.phase == phase && it.seat == me } < 10) { "rate" }
        } else {
            require(speaker() == i && text.length <= 100) { "chat_len" }
            require(lines.none { it.phase.chat && normalized(it.text) == key }) { "chat_dup" }
        }
        return copy(lines = lines + Line(i, phase, text), revision = revision + 1,
            addressed = bots.find { it != i && Regex("\\b" + seats[it].alias + "\\b", RegexOption.IGNORE_CASE).containsMatchIn(text) }
                ?: lines.filter { it.phase.clue && it.seat in bots && it.seat != i && it.text.length >= 3 &&
                    text.contains(it.text, ignoreCase = true) }.map { it.seat }.distinct().singleOrNull(),
            lastChat = if (i == me) now else lastChat,
            nextBot = when {
                i == me -> minOf(nextBot, now + 1500)
                phase == Phase.EXTRA -> now + 5500
                else -> now + 6500 + (pace.getOrNull(bots.firstOrNull { it != i } ?: -1) ?: 4000)
            })
    }
    companion object {
        fun start(id: String, category: String, word: String, now: Long, random: Random): Match {
            require(normalized(word).isNotBlank())
            val names = listOf("Maja","Kuba","Iga","Jan","Olek","Lena","Ola","Adam").shuffled(random)
            val icons = listOf("🦊","🐧","🐯","🐼","🐸","🐙").shuffled(random)
            return Match(id, List(3) { Seat(names[it], icons[it]) }, random.nextInt(3), random.nextInt(3),
                category, word, (0..2).shuffled(random), (0..7).shuffled(random).take(3), now + ONLINE_INTRO_MS)
        }
    }
}
