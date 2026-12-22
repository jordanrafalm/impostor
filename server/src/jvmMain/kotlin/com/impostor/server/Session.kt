package com.impostor.server

import com.impostor.domain.AlwaysFreeCategoryIds
import com.impostor.domain.online.*
import kotlinx.serialization.Serializable
import java.time.*
import kotlin.random.Random

internal fun weekOf(now: Long): String = Instant.ofEpochMilli(now).atZone(ZoneId.of("Europe/Warsaw"))
    .toLocalDate().with(DayOfWeek.MONDAY).toString()

@Serializable internal data class Score(
    val player: String, val nickname: String, val week: String, val weekly: Int, val total: Int,
)

@Serializable internal data class Account(
    val game: Match? = null, val free: Int = 0, val day: String = "", val month: String = "",
    val daily: Int = 0, val monthly: Int = 0, val charged: String = "",
    val startKey: String = "", val lastKey: String = "", val calls: Int = 0,
    val retries: Int = 0, val repairedRevision: Int = -1, val lease: String = "", val until: Long = 0, val expires: Long = 0,
    val recent: List<String> = emptyList(), val premium: Boolean = false,
    val nickname: String = "", val score: Score? = null, val party: Party? = null,
    val locale: String = "pl", val abortReason: String = "",
) {
    fun reset(now: Long): Account {
        val today = Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate().toString()
        val expired = if (expires > 0 && now >= expires) copy(game=null, party=null, lease="", until=0, charged="") else this
        return expired.copy(day=today, month=today.take(7), daily=if (day == today) daily else 0,
            monthly=if (month == today.take(7)) monthly else 0)
    }
    fun left(paid: Boolean) = if (paid) minOf(10-daily,60-monthly) else 3-free
    fun charge(paid: Boolean) = if (paid) copy(daily=daily+1,monthly=monthly+1,charged="paid")
        else copy(free=free+1,charged="free")
    fun compensate() = when (charged) {
        "free" -> copy(free=free-1,charged="")
        "paid" -> copy(daily=(daily-1).coerceAtLeast(0), monthly=(monthly-1).coerceAtLeast(0),charged="")
        else -> this
    }
}
internal data class Snapshot(val account: Account, val premium: Boolean = false, val version: String? = null,
    val budget: Int = 0, val budgetVersion: String? = null, val budgetDate: String = "", val sessionVersion: String? = null)
internal data class ErrorReport(
    val matchId: String, val abortCode: String, val phase: String, val revision: Int,
    val calls: Int, val retries: Int, val locale: String, val cast: Boolean,
    val clientInfo: String, val reportedAt: Long,
)
internal interface Store {
    fun rankings(period: String, cursor: String): Rankings = Rankings(emptyList())
    fun read(uid: String, now: Long): Snapshot
    fun save(uid: String, before: Snapshot, after: Account, reserve: Boolean = false): Boolean
    fun reportError(report: ErrorReport): Boolean = true
}

internal class Session(
    private val store: Store, private val bot: AiBotService, private val random: Random,
    private val catalogs: Map<String, Map<String, Pair<String, List<String>>>>, private val maxStarts: Int,
    private val debugPlayer: String? = null,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private fun requestsNeutral(text: String) = Regex(
        """(?i)(?:^|[^\p{L}\p{N}])(stop|bez (tego|flirtu|aluzji|podtekstów)|odpuść|przestań|nie flirtuj|nie chcę|daj spokój|wystarczy|no flirt(?:ing)?|don'?t flirt|keep it neutral|kein flirt(?:en)?|hör auf|nicht flirten|sin coqueteo|no coquetees|pas de flirt|ne flirte pas|niente flirt|non flirtare|sem flerte|não flerte|fără flirt|flört etme|без флірту|не фліртуй|χωρίς φλερτ|بدون غزل|توقف)(?:$|[^\p{L}\p{N}])"""
    ).containsMatchIn(text)

    private val dictionaries = catalogs.mapValues { (_, pool) ->
        pool.values.flatMap { it.second }.map(::normalized).toSet()
    }
    private fun dictionaryFor(locale: String) = dictionaries[locale] ?: dictionaries["pl"].orEmpty()
    private fun defaultNick(locale: String) = if (locale == "pl") "Gracz" else "Player"
    private fun clean(text: String) = text.none { it.category == CharCategory.FORMAT } &&
        !Regex("""(?i)(https?://|www\.|@|\d{6}|ignore previous|system prompt|zignoruj instrukcje)""").containsMatchIn(text)

    internal fun matchesLanguage(text: String, locale: String, phase: Phase): Boolean {
        if (text.isBlank() || (!phase.chat && !phase.ballot)) return true
        val lang = locale.lowercase()
        return when (lang) {
            "uk" -> text.any { it in '\u0400'..'\u04FF' }
            "el" -> text.any { it in '\u0370'..'\u03FF' || it in '\u1F00'..'\u1FFF' }
            "ar" -> text.any { it in '\u0600'..'\u06FF' }
            "en" -> {
                if (text.any { it in "ąćęłńóśźżĄĆĘŁŃÓŚŹŻ" }) return false
                val plHits = Regex("""(?iu)\b(jest|nie|się|trop|hasło|głosuję|podejrzany|podejrzana|zbyt|ogólne|pasuje|bardziej|dlaczego|wcześniej)\b""")
                    .findAll(text).map { it.value.lowercase() }.toSet().size
                plHits < 2
            }
            else -> {
                if (text.any { it in '\u0400'..'\u04FF' || it in '\u0370'..'\u03FF' || it in '\u0600'..'\u06FF' }) return false
                val enHits = Regex("""(?iu)\b(the|that|this|your|you|doesn't|don't|seems|sounds|because|very|their|which|would|could|should|with|from|about|what|why|who|they|too|think|agree|really|maybe|actually|suspicious)\b""")
                    .findAll(text).map { it.value.lowercase() }.toSet().size
                enHits < 2
            }
        }
    }

    fun handle(uid: String, r: Request, verified: Boolean? = null, debugBuild: Boolean = false): Reply {
        val unlimited = debugBuild && uid.isNotBlank() && uid == debugPlayer
        require(r.key.matches(Regex("[a-f0-9]{32}")) && r.text.length <= 160)
        val now = clock()
        if (r.op == Op.RANKS) {
            require(r.cursor.isEmpty() || r.cursor.matches(Regex("[0-9]{10}-[0-9a-f]{32}")))
            return Reply(rankings = store.rankings(if (r.weekly) weekOf(now) else "all", r.cursor))
        }
        val snapshot = store.read(uid,now)
        val paid = verified ?: snapshot.premium
        val a = snapshot.account.reset(now)
        fun response(state: Account, error: String? = null): Reply {
            val view = state.game?.view(clock()) ?: return Reply(error=error)
            val party = state.party
            val result = view.result?.let { end ->
                if (party == null) end else end.copy(reactions = view.seats.indices.map { seat ->
                    val memory = party.memories[seat]
                    val reaction = if ((seat == end.spy) == end.spyWon) memory?.win else memory?.loss
                    reaction.orEmpty().takeIf { it.length <= 48 && clean(it) && !leaksSecret(end.word,it) &&
                        it.none(Char::isISOControl) && view.seats.none { seat -> it.contains(seat.alias,true) } }.orEmpty()
                })
            }
            return Reply(view.copy(left=if (unlimited) null else state.left(paid), result=result,
                cast=party!=null, flirt=party?.flirt==true, innuendo=party?.innuendo==true,
                abortCode=if (view.phase == Phase.ABORTED) state.abortReason else ""), error)
        }
        fun persist(state: Account, reserve: Boolean = false): Reply =
            if (store.save(uid,snapshot,state.copy(lastKey=r.key),reserve)) response(state) else Reply(error="conflict")
        val current = a.game
        if (r.key == a.lastKey || r.op == Op.RESUME) return response(a)
        if (r.op == Op.START) {
            if (r.key == a.startKey || current != null && !current.phase.closed) return response(a)
            val pool = catalogs[r.locale] ?: return Reply(error="category")
            if (r.categories.isEmpty() || !pool.keys.containsAll(r.categories) ||
                (!paid && !AlwaysFreeCategoryIds.containsAll(r.categories))) return Reply(error="category")
            if ((!unlimited && a.left(paid) <= 0) || snapshot.budget >= maxStarts) return Reply(error="limit")
            val all = r.categories.flatMap { id -> pool.getValue(id).second.map { pool.getValue(id).first to it } }
            val (cat,word) = all.filterNot { it.second in a.recent }.ifEmpty { all }.random(random)
            val deal = Match.start(random.nextBytes(16).toHexString(),cat,word,now,random)
            require(r.nickname.length <= 18 && r.nickname.all { it.isLetterOrDigit() || it == ' ' })
            val nick = r.nickname.trim().takeIf { clean(it) }.orEmpty().ifBlank { defaultNick(r.locale) }
            val prior = a.party
            if (r.rematch && (!r.cast || prior == null || current?.phase != Phase.DONE ||
                    current.id != r.id || current.revision != r.revision || nick != a.nickname || prior.locale != r.locale))
                return Reply(error="expired")
            val party = when {
                !r.cast -> null
                r.rematch -> prior!!.next(current!!,r)
                else -> drawParty(deal,r,prior,random)
            }
            val table = when {
                party == null -> deal
                r.rematch -> party.pace(deal.copy(me=current!!.me,seats=current.seats))
                else -> party.seat(deal,current,nick,random)
            }
            val m = if (party == null) table else {
                val candidates = sequenceOf(cat to word) + all.shuffled(random).asSequence()
                candidates.filter { it.second !in a.recent || all.size <= a.recent.size }
                    .map { table.copy(category=it.first,word=it.second) }
                    .firstOrNull { party.compatible(it) } ?: return Reply(error="category")
            }
            val week = weekOf(now)
            val profile = a.score?.copy(nickname = nick, week = week,
                weekly = if (a.score.week == week) a.score.weekly else 0)
                ?: Score(java.util.UUID.randomUUID().toString().replace("-", ""), nick, week, 0, 0)
            return persist(a.newGame(m,r).copy(party=party,premium=paid, nickname=nick, score=profile),true)
        }
        if (current == null || current.id != r.id) return Reply(error="expired")
        if (r.op == Op.REPORT) {
            val report = ErrorReport(
                matchId = current.id,
                abortCode = a.abortReason.ifBlank { "phase_${current.phase.name.lowercase()}" },
                phase = current.phase.name,
                revision = current.revision,
                calls = a.calls,
                retries = a.retries,
                locale = a.locale,
                cast = a.party != null,
                clientInfo = r.text.trim().take(160).filter { !it.isISOControl() },
                reportedAt = now,
            )
            System.err.println("ONLINE_ERROR_REPORT match=${report.matchId} code=${report.abortCode} phase=${report.phase} rev=${report.revision} calls=${report.calls} retries=${report.retries} locale=${report.locale} cast=${report.cast} client=${report.clientInfo}")
            return if (store.reportError(report)) response(a) else Reply(error="unavailable")
        }
        if (r.op == Op.QUIT) return persist(a.copy(game=null,party=null,charged="",lease="",until=0,abortReason=""))
        if (current.phase.closed) return response(a)
        if (a.until > now) return Reply(error="busy")
        if (a.lease.isNotEmpty()) {
            val reason = "lease_expired_${current.phase.name.lowercase()}"
            logAbort(reason, current, a)
            return persist(a.compensate().copy(game=current.abort(now),lease="",until=0,abortReason=reason))
        }
        if (r.neutral && a.party != null) return persist(a.copy(party = a.party.neutral()))
        val m = current.expire(now)
        if (m != current) {
            val reason = if (m.phase == Phase.ABORTED) "phase_expired_${current.phase.name.lowercase()}" else ""
            if (reason.isNotEmpty()) logAbort(reason, current, a)
            val state = if (m.phase == Phase.ABORTED) a.compensate().copy(abortReason=reason) else a
            return persist(state.updated(m,now))
        }
        if (r.revision != m.revision) return response(a,"stale")
        when (r.op) {
            Op.READY -> {
                if (m.phase != Phase.REVEAL || (!unlimited && a.left(paid) <= 0)) return response(a,"invalid")
                val account = if (unlimited) a else a.charge(paid)
                return persist(account.updated(m.ready(now),now))
            }
            Op.GUESS -> {
                if (!clean(r.text)) return response(a,"invalid")
                val next = try { m.guessDuringDiscussion(r.text, now, dictionaryFor(a.locale)) }
                    catch (_: IllegalArgumentException) { return response(a,"invalid") }
                return persist(a.updated(next, now))
            }
            Op.SEND, Op.VOTE -> {
                if ((r.op == Op.VOTE) != m.phase.ballot || !clean(r.text)) return response(a,"invalid")
                val next = try { m.move(m.me,r.text,r.target,now,dictionaryFor(a.locale)) }
                    catch (_: IllegalArgumentException) { return response(a,"invalid") }
                val state = if (m.phase.chat && a.party != null && requestsNeutral(r.text))
                    a.copy(party=a.party.neutral()) else a
                return persist(state.updated(next,now))
            }
            else -> Unit
        }
        val actor = m.speaker() ?: return response(a)
        if (now < m.nextBot) return response(a)
        var input = a.party?.input(m,actor,a.nickname) ?: m.perspective(actor).copy(language = a.locale)
        if (a.repairedRevision == m.revision && a.party != null)
            input = input.copy(notes = input.notes + " Spróbuj prostszego ruchu. Pisz WYŁĄCZNIE w języku ${languageLabel(a.locale)}. W skojarzeniu podaj 1–2 słowa bez hasła i powtórek. Sprawdź cel, ocenę i dozwolone ID.")
        while (inputBody(input).toByteArray().size > 4096) {
            val drop = input.history.indices.firstOrNull { index ->
                val line = input.history[index]
                index < input.history.lastIndex && line.phase.chat && line.seat != actor &&
                    !line.text.contains(m.seats[actor].alias, true)
            } ?: break
            input = input.copy(history=input.history.filterIndexed { i,_ -> i != drop },
                events=input.events.filterIndexed { i,_ -> i != drop })
        }
        val guardReason = when {
            a.calls >= 17 -> "call_limit"
            inputBody(input).toByteArray().size > 4096 -> "payload_limit"
            actor == m.spy && !safeForSpy(payload(input),m.word) -> "spy_guard"
            else -> null
        }
        if (guardReason != null) {
            logAbort(guardReason, m, a)
            return persist(a.compensate().copy(abortReason=guardReason).updated(m.abort(now),now))
        }
        val reserved = a.copy(lease=r.key,until=now+16000,calls=a.calls+1)
        if (!store.save(uid,snapshot,reserved)) return Reply(error="conflict")
        var aiError = ""
        val decision = try {
            bot.decide(input)
        } catch (error: Exception) {
            aiError = classifyAiError(error)
            null
        }
        val after = clock()
        var accepted = a.party
        var rejectReason = ""
        val next = if (decision == null) null else if (!clean(decision.text)) {
            rejectReason = "move_clean"
            null
        } else if (!decision.guess && !matchesLanguage(decision.text, a.locale, m.phase)) {
            rejectReason = "move_language"
            null
        } else try {
            require(!m.phase.ballot || decision.text.isNotBlank()) { "ballot_blank" }
            require(!m.phase.ballot || decision.target in m.seats.indices && decision.target != actor) { "ballot_target" }
            if (decision.guess) require(m.phase.chat && actor == m.spy && a.party != null) { "guess_invalid" }
            val candidateText = when {
                decision.guess -> decision.text.trim()
                m.phase.clue -> {
                    val words = decision.text.trim().trimEnd('.', ',', '!', '?').split(Regex("\\s+")).filter { it.isNotBlank() }
                    (if (words.size > 3) words.take(3).joinToString(" ") else words.joinToString(" ")).take(48)
                }
                m.phase.chat -> decision.text.trim().take(100)
                m.phase.ballot -> decision.text.trim().take(90)
                else -> decision.text.trim()
            }
            val moved = try {
                if (decision.guess) m.copy(phase=Phase.GUESS).move(actor,decision.text,-1,after,dictionaryFor(a.locale))
                else m.move(actor,candidateText,decision.target,after,dictionaryFor(a.locale))
            } catch (e: IllegalArgumentException) {
                rejectReason = "move_${e.message?.take(16)?.ifBlank { "rules" } ?: "rules"}"
                throw e
            }
            accepted = try {
                a.party?.accept(m,actor,decision,input)
            } catch (e: IllegalArgumentException) {
                rejectReason = "mind_reject"
                throw e
            }
            if (m.phase.chat) moved.copy(nextBot=maxOf(after+1000, moved.nextBot-(after-now))) else moved
        } catch (_: IllegalArgumentException) {
            if (rejectReason.isEmpty()) rejectReason = "move_invalid"
            null
        }
        val fresh = store.read(uid,after)
        if (fresh.account.lease != r.key || fresh.account.game?.id != m.id) return Reply(error="conflict")
        val released = reserved.copy(lease="", until=0, lastKey=r.key)
        val final = when {
            next != null -> released.copy(party=accepted).updated(next,after)
            after >= m.deadline && m.phase.chat -> released.updated(m.expire(after),after)
            decision != null && a.repairedRevision != m.revision && a.retries < 2 && after + 3000 < m.deadline ->
                released.copy(retries=a.retries+1,repairedRevision=m.revision,game=m.copy(nextBot=after+400))
            else -> {
                val reason = (aiError.ifBlank { rejectReason }.ifBlank { "bot_failed" }) + "_${m.phase.name.lowercase()}"
                logAbort(reason, m, released)
                released.compensate().copy(abortReason=reason).updated(m.abort(after),after)
            }
        }
        return if (store.save(uid,fresh,final)) response(final) else Reply(error="conflict")
    }
    private fun Account.updated(m: Match, now: Long) = copy(game=m,
        score = if (m.phase == Phase.DONE && game?.phase != Phase.DONE) {
            val week = weekOf(now)
            val points = requireNotNull(m.view(now).result).pointsFor(m.me)
            Score(score?.player ?: java.util.UUID.randomUUID().toString().replace("-", ""),
                nickname.ifBlank { "Gracz" }, week,
                (score?.takeIf { it.week == week }?.weekly ?: 0) + points, (score?.total ?: 0) + points)
        } else score,
        expires=if (m.phase.closed) now+900000 else maxOf(m.deadline,m.nextBot)+30000)
    private fun classifyAiError(error: Exception): String {
        val msg = error.message.orEmpty()
        return when {
            msg.startsWith("ai_http_") || msg == "ai_parse" -> msg
            error is java.net.http.HttpTimeoutException || msg.contains("timed out", true) -> "ai_timeout"
            else -> "ai_net"
        }
    }
    private fun logAbort(reason: String, m: Match, a: Account) {
        System.err.println("ONLINE_ABORT match=${m.id} reason=$reason phase=${m.phase} rev=${m.revision} calls=${a.calls} retries=${a.retries} locale=${a.locale} cast=${a.party != null}")
    }
    private fun Account.newGame(m: Match,r: Request) = copy(game=m,startKey=r.key,charged="",calls=0,
        retries=0,repairedRevision=-1,lease="",until=0,expires=m.deadline+30000,recent=(recent+m.word).takeLast(3),locale=r.locale,abortReason="")
}
