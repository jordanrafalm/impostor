package com.impostor.data.online

import com.impostor.domain.Prompt
import com.impostor.domain.online.*
import kotlin.random.Random
import kotlin.time.TimeSource

/** Explicit debug-only training, never a fallback for a network failure. */
class Practice(
    private val prompts: List<Prompt>,
    private val names: Map<String,String>,
    private val clock: () -> Long = TimeSource.Monotonic.markNow().let { start -> { start.elapsedNow().inWholeMilliseconds } },
    private val random: Random = Random.Default,
) : OnlineSessionRepository {
    private var state: Match? = null
    private val hints = listOf(
        "frak lód dziób marsz", "wąsy płetwa piłka basen", "sanie poroże święta północ",
        "orzech park ogon rudy", "nora paski noc las",
        "bramka walizka odprawa paszport", "cisza regały termin zakładka", "eksponat bilet historia sztuka",
        "piasek upał karawana wydma", "pomost woda łódka ryby",
        "parkiet obręcz kozioł tablica", "plaża blok odbicie set", "lotka ogród rakietka siatka",
        "krążek kij tafla bramka", "kort serwis rakieta aut",
        "piec trójkąt ser karton", "pałeczki ryż rolka ryba", "niedziela makaron marchew łyżka",
        "farsz babcia ciasto widelec", "patelnia dżem rulon mleko",
        "fotel szkliwo wiertło plomba", "recepta kitel gabinet kolejka", "łapa smycz szczepienie sierść",
        "skalpel maska sala szwy", "kreda klasa ocena dzwonek",
    ).map { it.split(" ") }
    private val words = pilotWords.values.flatten().zip(hints).toMap()
    private val bot = AiBotService { p ->
        val others = p.aliases.indices.filter { it != p.actor }
        val target = others.random(random)
        val known = words.maxBy { (_, clues) -> p.history.count { it.text.lowercase() in clues } }
        val text = when {
            p.phase.clue -> (words[p.card].orEmpty() + listOf("ruch","wakacje","kolor","emocje","poranek","spokój","przerwa"))
                .first { clue -> p.history.none { normalized(it.text) == normalized(clue) } }
            p.phase.chat -> listOf("A skąd ten trop?", "To pasuje do wszystkiego XD", "Drugi trop mnie zastanawia.",
                "No dobra, może masz rację", "Dalej mam wątpliwości", "Kogo obstawiasz?", "Nie kupuję tego 😅")
                .filterNot { t -> p.history.any { it.text == t } }.randomOrNull(random) ?: "Serio?"
            p.phase.ballot -> "Nie przekonały mnie te skojarzenia."
            else -> known.key
        }
        Decision(text, target)
    }
    override suspend fun execute(request: Request): Reply {
        val now = clock()
        if (request.op == Op.START) {
            val inCategory = prompts.filter { it.categoryId in request.categories }
            val prompt = inCategory.filter { it.text in pilotWords[it.categoryId].orEmpty() }.ifEmpty { inCategory }
                .randomOrNull(random) ?: return Reply(error = "category")
            state = Match.start(request.key, names.getValue(prompt.categoryId), prompt.text, now, random)
        }
        val original = state ?: return Reply()
        var m = original.expire(now)
        try {
            if (request.op == Op.QUIT) { state = null; return Reply() }
            if (request.revision == m.revision && request.id == m.id) {
                when (request.op) {
                    Op.GUESS -> m = m.guessDuringDiscussion(request.text, now, words.keys.map(::normalized).toSet())
                    Op.READY -> m = m.ready(now)
                    Op.VOTE, Op.SEND -> m = m.move(m.me, request.text, request.target, now, words.keys.map(::normalized).toSet())
                    Op.STEP -> m.speaker()?.takeIf { now >= m.nextBot }?.let {
                        val d = bot.decide(m.perspective(it))
                        m = m.move(it, d.text, d.target, now)
                    }
                    else -> Unit
                }
            }
        } catch (_: IllegalArgumentException) {
            if (request.op != Op.STEP) return Reply(original.view(now), "invalid")
            m = m.abort(now)
        }
        state = m
        return Reply(m.view(now))
    }
}
