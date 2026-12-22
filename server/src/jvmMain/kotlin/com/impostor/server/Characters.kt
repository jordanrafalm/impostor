package com.impostor.server

import com.impostor.domain.online.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt
import kotlin.random.Random

@Serializable
internal data class Character(
    val id: String, val name: String, val traits: Map<String, Int>, val voice: String, val extra: String,
)

internal val characters by lazy {
    val source = requireNotNull(Character::class.java.getResourceAsStream("/characters.json"))
    Json.decodeFromString<List<Character>>(source.bufferedReader().use { it.readText() })
        .associateBy { it.id }.also { cards ->
            require(cards.size == 16 && cards.values.map { normalized(it.name) }.distinct().size == 16 &&
                cards.values.all { card ->
                    card.traits.keys == cards.values.first().traits.keys && card.traits.size == 19 &&
                        card.traits.values.all { it in 0..100 } && card.name.isNotBlank()
                })
        }
}

@Serializable
internal data class Profile(
    val primary: String, val secondary: String?, val age: Int, val traits: Map<String, Int>,
    val voice: String, val extra: String,
) {
    operator fun get(key: String) = traits.getValue(key)
    val initiative get() = (7 * this["talkativeness"] + 3 * this["attentionSeeking"]) / 10
    val delay get() = 6000 - 40 * this["impulsiveness"]
}

@Serializable
internal data class Party(
    val profiles: Map<Int, Profile>, val flirt: Boolean, val innuendo: Boolean,
    val memories: Map<Int, Mind> = emptyMap(), val souvenirs: List<String> = emptyList(),
    val pastPairs: List<List<String>> = emptyList(), val locale: String = "pl",
) {
    fun neutral() = copy(flirt = false, innuendo = false,
        memories = memories.mapValues { (_, mind) -> mind.copy(win = "", loss = "") })
    fun next(previous: Match, request: Request): Party {
        val changed = previous.votes.firstOrNull { v ->
            v.phase == Phase.REVOTE && previous.votes.any {
                it.phase == Phase.VOTE && it.seat == v.seat && it.target != v.target
            }
        }
        val fact = when {
            changed != null -> "W dogrywce miejsce ${changed.seat} zmieniło głos."
            previous.votes.any { it.phase == Phase.REVOTE } -> "Była dogrywka."
            previous.lines.any { it.phase.chat && '?' in it.text } -> "W dyskusji padło pytanie."
            else -> ""
        }
        return copy(memories = emptyMap(), souvenirs = (souvenirs + fact).takeLast(3),
            flirt = flirt && request.adult && request.flirt, innuendo = innuendo && request.adult && request.innuendo)
    }

    fun seat(match: Match, previous: Match?, nick: String, random: Random): Match {
        val botNames = profiles.values.map { normalized(characters.getValue(it.primary).name) }.toSet()
        val used = (previous?.seats.orEmpty().map { normalized(it.alias) } + normalized(nick) + botNames).toMutableSet()
        val icons = listOf("🦊","🐧","🐯","🐼","🐸","🐙","🐻","🐨","🦁","🐵","🦉","🐰")
            .filter { icon -> previous?.seats?.none { it.avatar == icon } != false }.shuffled(random)
        val seats = match.seats.mapIndexed { i, old ->
            val fixed = profiles[i]?.let { characters.getValue(it.primary).name }
            val chosen = if (fixed != null) fixed else {
                val aliases = listOf(old.alias,"Kuba","Maja","Iga","Jan","Olek","Lena","Ola","Adam","Tomek","Zosia","Emil")
                aliases.shuffled(random).first { normalized(it) !in used && !leaksSecret(match.word, it) }
            }
            used.add(normalized(chosen))
            Seat(chosen, icons[i])
        }
        return pace(match.copy(seats = seats))
    }

    fun pace(match: Match) = match.copy(
        initiative = match.seats.indices.map { profiles[it]?.initiative ?: 0 },
        pace = match.seats.indices.map { profiles[it]?.delay ?: 3000 },
    )
}

private val boosted = listOf("COMEDIAN ANALYTICAL","SILENT PSYCHOLOGIST","PARTY_ANIMAL PSYCHOLOGIST",
    "ANALYTICAL MANIPULATOR","GOOFY COMEDIAN","COMEDIAN DIRTY_MIND","FLIRTY ANALYTICAL",
    "FLIRTY COMEDIAN","FLIRTY PARANOID","FLIRTY DIRTY_MIND","DIRTY_MIND PSYCHOLOGIST").map { it.split(" ").toSet() }
private val risky = listOf("RUDE GOOFY","RUDE PRINCESS","REBEL KNOW_IT_ALL","TROLL INNOCENT",
    "TROLL MANIPULATOR","PARANOID MANIPULATOR").map { it.split(" ").toSet() }

internal fun drawParty(match: Match, request: Request, prior: Party?, random: Random): Party {
    val flirt = request.adult && request.flirt
    val jokes = request.adult && request.innuendo
    val playerNick = normalized(request.nickname)
    val pool = characters.keys.filter {
        (it != "FLIRTY" || flirt) && (it != "DIRTY_MIND" || jokes) &&
            normalized(characters.getValue(it).name) != playerNick
    }
    val recent = prior?.pastPairs.orEmpty()
    val pairs = pool.flatMapIndexed { i, first -> pool.drop(i + 1).map { second -> listOf(first, second) } }
        .filterNot { it.toSet() == recent.lastOrNull()?.toSet() }
    val weights = pairs.map { pair ->
        val base = when (pair.toSet()) { in boosted -> 1.4; in risky -> .35; else -> 1.0 }
        val spicyBoost = if ("FLIRTY" in pair || "DIRTY_MIND" in pair) 1.8 else 1.0
        recent.takeLast(1).flatten().fold(base * spicyBoost) { w, card -> if (card in pair) w * .4 else w }
    }
    var cursor = random.nextDouble(weights.sum())
    val pair = pairs[weights.indices.firstOrNull { cursor -= weights[it]; cursor <= 0 } ?: pairs.lastIndex].shuffled(random)
    val profiles = match.bots.zip(pair).associate { (seat, name) ->
        val card = characters.getValue(name)
        val addition = if (random.nextInt(100) < 35) characters.getValue((pool - pair.toSet()).random(random)) else null
        val vary = card.traits.keys.filter { card.traits.getValue(it) > 0 && it !in listOf("flirt","sexualInnuendo") }
            .shuffled(random).take(random.nextInt(3, 7))
        val traits = card.traits.mapValues { (key, base) ->
            val mixed = (.8 * base + .2 * (addition?.traits?.get(key) ?: base)).roundToInt()
            val drift = if (key in vary) random.nextInt(6) - random.nextInt(6) else 0
            when {
                key == "flirt" && !flirt || key == "sexualInnuendo" && !jokes -> 0
                name == "SILENT" && key in listOf("emojiUsage","vulgarity","flirt","sexualInnuendo") -> 0
                name == "SILENT" && key == "talkativeness" -> (mixed + drift).coerceIn(0,22)
                else -> (mixed + drift).coerceIn(0,100)
            }
        }
        seat to Profile(name, addition?.id, random.nextInt(21,66), traits, card.voice, addition?.extra.orEmpty())
    }
    return Party(profiles, flirt, jokes, pastPairs = (recent + listOf(pair)).takeLast(3), locale = request.locale)
}
