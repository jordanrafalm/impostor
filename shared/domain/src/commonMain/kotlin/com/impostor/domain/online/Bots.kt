package com.impostor.domain.online

import kotlinx.serialization.Serializable

@Serializable data class Perspective(
    val actor: Int, val aliases: List<String>, val style: String, val category: String,
    val phase: Phase, val history: List<Line>, val card: String? = null,
    val notes: String = "", val events: List<Int> = emptyList(), val language: String = "pl",
    val tone: String = "", val strategy: String = "",
)
fun Match.perspective(actor: Int): Perspective {
    require(actor in bots && !phase.closed)
    return Perspective(actor, seats.map { it.alias }, listOf(
        "Zestawiaj sprzeczności i skłócaj innych", "Żartuj krótko, czasem XD",
        "Porównuj konkretne tropy jak detektyw", "Nieśmiało dopytuj",
        "Prowokuj do obrony, bez obrażania", "Odpisuj bardzo zwięźle",
        "Pewnie i zaczepnie, bez seksualizacji", "Zaskakuj skojarzeniami",
    )[styles[actor]], category, phase, lines.filter { it.phase.clue } + lines.filter { it.phase.chat }.takeLast(6),
        word.takeUnless { actor == spy })
}

@Serializable data class Evidence(val event: Int, val tag: String, val strength: Int)
@Serializable data class Hypothesis(val label: String, val weight: Int, val support: List<Int>)
@Serializable data class Decision(
    val text: String, val target: Int,
    val evidence: List<Evidence> = emptyList(), val hypotheses: List<Hypothesis> = emptyList(),
    val pressure: List<Int> = emptyList(), val expected: List<Int> = emptyList(),
    val strategy: String = "", val commitment: String = "", val guess: Boolean = false,
    val win: String = "", val loss: String = "",
)
fun interface AiBotService { fun decide(input: Perspective): Decision }

/** Categories excluded from ONLINE due to third-party AI content filters. */
val onlineExcludedCategoryIds = setOf("sex", "adult", "flirt")

/** Local scripted practice pool. */
val pilotWords = mapOf(
    "animals" to listOf("Pingwin","Foka","Renifer","Wiewiórka","Borsuk"),
    "places" to listOf("Lotnisko","Biblioteka","Muzeum","Pustynia","Jezioro"),
    "sports" to listOf("Koszykówka","Siatkówka","Badminton","Hokej","Tenis"),
    "food" to listOf("Pizza","Sushi","Rosół","Pierogi","Naleśniki"),
    "professions" to listOf("Dentysta","Lekarz","Weterynarz","Chirurg","Nauczyciel"),
)
