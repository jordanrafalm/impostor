package com.impostor.server

import com.impostor.domain.online.*
import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.roundToInt

@Serializable
internal data class Mind(
    val through: Int = 0, val evidence: List<Evidence> = emptyList(),
    val hypotheses: List<Hypothesis> = emptyList(), val pressure: List<Int> = emptyList(),
    val expected: List<Int> = emptyList(), val strategy: String = "",
    val commitments: List<String> = emptyList(), val win: String = "", val loss: String = "",
)

private val signals = mapOf("fit" to -1.1, "broad" to .45, "mismatch" to .75,
    "coherent" to -.85, "shift" to .60, "defense" to -1.35, "inconsistent" to .65,
    "pressure" to 0.0, "echo" to .35, "support" to 0.0, "joke" to 0.0, "neutral" to 0.0)

// Only facts preceding this clue can discount its independence.
internal fun independence(lines: List<Line>, index: Int): Double {
    val clue = normalized(lines[index].text)
    val earlier = lines.take(index).filter { it.phase.clue && it.text.isNotBlank() }
    if (earlier.any { normalized(it.text).commonPrefixWith(clue).length >= 4 }) return .1
    return 1.0 / (1 + .14 * earlier.size)
}

internal fun Mind.suspicion(m: Match, actor: Int): Map<Int,Int> {
    val (x,y) = m.seats.indices.filter { it != actor }
    fun balance(seat: Int) = evidence.sumOf { e ->
        val l = m.lines[e.event]
        if (l.seat != seat || l.text.isBlank()) 0.0 else {
            val scale = if (e.tag == "fit") independence(m.lines,e.event) else 1.0
            signals.getValue(e.tag) * scale * e.strength / 100.0
        }
    }
    val first = (100 / (1 + exp(balance(y) - balance(x)))).roundToInt().coerceIn(5,95)
    return mapOf(x to first, y to 100-first)
}

private fun Mind.relations(m: Match, actor: Int) = m.seats.indices.filter { it != actor }.map { seat ->
    val events = evidence.filter { m.lines[it.event].seat == seat }
    val trust = events.sumOf { when(it.tag) { "defense","coherent" -> 1.0; "inconsistent" -> -1.0; else -> 0.0 } }
    val tension = events.count { it.tag == "pressure" && it.event >= m.lines.size - 4 }
    val warmth = events.count { it.tag in listOf("joke","support") }
    "$seat:${trust.toInt().coerceIn(-3,3)}/${warmth.coerceAtMost(3)}/${tension.coerceAtMost(3)}"
}

internal fun Party.input(m: Match, actor: Int, nick: String): Perspective {
    val profile = profiles.getValue(actor)
    val mind = memories[actor] ?: Mind()
    val spy = actor == m.spy
    val alias = m.seats[actor].alias
    val pending = m.lines.indices.lastOrNull { i ->
        m.lines[i].phase.chat && m.lines[i].text.contains(alias,true) &&
            m.lines.drop(i+1).none { it.seat == actor && it.phase.chat }
    }
    val indexes = m.lines.indices.toList()
    val history = indexes.map { index ->
        val l = m.lines[index]
        if (nick.isBlank()) l else l.copy(text = Regex("(?iu)\\b" + Regex.escape(nick) + "\\b")
            .replace(l.text, m.seats[m.me].alias))
    }
    val notes = buildString {
        append("Oceniono przed ID ${mind.through}. Relacje miejsce:zaufanie/sympatia/napięcie ${mind.relations(m,actor)}. ")
        append("Zarzuty ID ${mind.pressure}. Strategia ${mind.strategy}. Deklaracje ${mind.commitments}. ")
        append("Dowody ID:tag ${mind.evidence.takeLast(8).map { it.event to it.tag }}. ")
        append("Własne głosy ${m.votes.filter { it.seat == actor }.map { it.target }}. ")
        if (spy) {
            append("Poprzednie wagi i ID dowodów ${mind.hypotheses.map { it.weight to it.support }}. Prognozy ${mind.expected}. ")
        } else append("Podejrzenia % ${mind.suspicion(m,actor)}. ")
        if (pending != null) append("Odpowiedz na ID $pending. ")
        if (actor == m.bots.first() && m.phase.chat && m.lines.none { it.phase.chat && it.seat == actor })
            append(souvenirs.lastOrNull { it.isNotBlank() }.orEmpty())
    }
    val style = buildString {
        val muted = (profile.primary == "FLIRTY" && !flirt) || (profile.primary == "DIRTY_MIND" && !innuendo)
        append(if (muted) "Serdecznie porównuj konkretne tropy, bez aluzji ani flirtu." else profile.voice)
        append(" Wiek ${profile.age}. Forma " + if (alias.endsWith("a") && alias != "Kuba") "żeńska." else "męska.")
        if (profile.extra.isNotEmpty() && (profile.secondary != "FLIRTY" || flirt) && (profile.secondary != "DIRTY_MIND" || innuendo)) append(" Dodatkowo, gdy pasuje: ${profile.extra}.")
        append(" Cel długości czatu ${16 + profile["talkativeness"] * 65 / 100} znaków.")
        if (m.lines.any { it.seat == actor && it.phase == m.phase && hasEmoji(it.text) } ||
            profile["emojiUsage"] * 4 / 5 <= (m.lines.size * 31 + profile.age) % 100) append(" Bez emoji i XD.")
        if (mind.relations(m,actor).any { it.endsWith("/2") || it.endsWith("/3") }) append(" Bez docinek. Uspokój rozmowę.")
    }
    return m.perspective(actor).copy(style = style, history = history, events = indexes, notes = notes,
        strategy = profile.traits.filterKeys { (it != "flirt" || flirt) && (it != "sexualInnuendo" || innuendo) }.entries.joinToString(" "),
        language = locale, tone = buildString {
            if (flirt) append("Dozwolony lekki, figlarny flirt i zalotne zaczepki od pierwszej wiadomości, dopóki nikt nie poprosi o przerwanie. ")
            if (innuendo) append("Dozwolone pikantne, dwuznaczne gry słów z przymrużeniem oka, bez wulgarności.")
        })
}

internal fun hasEmoji(text: String) = text.contains("XD",true) || text.any { it.isHighSurrogate() || it in '☀'..'➿' }

internal fun Party.accept(m: Match, actor: Int, d: Decision, input: Perspective): Party {
    val old = memories[actor] ?: Mind()
    val spy = actor == m.spy
    val validEvents = input.events.toSet()
    val safePressure = d.pressure.filter { it in validEvents && m.lines[it].seat != actor }.distinct().take(4)
    val safeEvidence = d.evidence
        .filter { it.event in validEvents && m.lines[it.event].seat != actor && it.tag in signals }
        .map { it.copy(strength = it.strength.coerceIn(0, 100)) }
        .take(16)
    val safeHypotheses = d.hypotheses
        .mapNotNull { h ->
            val label = h.label.trim().take(64)
            if (label.isEmpty()) null else h.copy(
                label = label,
                weight = h.weight.coerceIn(0, 100),
                support = h.support.filter { it in validEvents && m.lines[it].seat != actor }.distinct().take(6),
            )
        }
        .take(4)
    val safeExpected = d.expected.filter { it in -1..2 }.take(3)
    val updates = safeEvidence.filter { it.event >= old.through }
        .distinctBy { it.event to it.tag }
    val evidence = (old.evidence + updates).takeLast(48)
    val labels = listOf("broad","bridge","specific","defend","redirect","vote","guess","check","support","accuse","clue")
    val total = safeHypotheses.sumOf { it.weight }.coerceAtLeast(95)
    val mind = Mind(m.lines.size, evidence,
        if (!spy) emptyList() else safeHypotheses.map { it.copy(weight = it.weight * 95 / total) },
        safePressure, if (spy) safeExpected else emptyList(), d.strategy.takeIf { it in labels }.orEmpty(),
        (old.commitments + d.commitment).filter { it in labels }.takeLast(3),
        if (m.phase.ballot) d.win.take(48) else old.win, if (m.phase.ballot) d.loss.take(48) else old.loss)
    return copy(memories = memories + (actor to mind))
}

// Check both seats before charging, independent of which one was dealt the hidden role.
internal fun Party.compatible(match: Match): Boolean {
    for (actor in match.bots) {
        val sample = match.copy(spy=actor, phase=Phase.TALK)
        val view = input(sample, actor, "")
        val fixed = neutral().input(sample, actor, "").style + view.style + " Bez emoji i XD. Bez docinek. Uspokój rozmowę. " +
            "Odpowiedz na ID. Spróbuj prostszego ruchu. Sprawdź cel, ocenę i dozwolone ID. " +
            "Dowody ID:tag. broad bridge specific defend redirect vote guess check support accuse clue " +
            souvenirs.joinToString(" ")
        if (!safeForSpy(fixed,match.word)) return false
        for (phase in listOf(Phase.FIRST,Phase.TALK,Phase.VOTE,Phase.GUESS)) {
            if (!safeForSpy(payload(view.copy(phase=phase)),match.word)) return false
        }
    }
    return true
}
