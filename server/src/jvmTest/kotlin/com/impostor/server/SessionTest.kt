package com.impostor.server

import com.impostor.domain.online.*
import kotlin.random.Random
import kotlin.test.*

private class Memory : Store {
    var state=Snapshot(Account())
    override fun read(uid: String, now: Long) = state
    override fun save(uid: String,before: Snapshot,after: Account,reserve: Boolean): Boolean {
        if (state != before) return false
        state = state.copy(account=after,budget=state.budget+if (reserve) 1 else 0)
        return true
    }
}
private class FakeAiBotService : AiBotService {
    val inputs=mutableListOf<Perspective>()
    override fun decide(input: Perspective): Decision {
        inputs += input
        return Decision("trop "+inputs.size,(input.actor+1)%3)
    }
}
class SessionTest {
    private val store=Memory()
    private val fake=FakeAiBotService()
    private var time=0L
    private val session=Session(store,fake,Random(23),catalogs(),20) { time }
    private fun send(r: Request)=session.handle("uid",r)
    private fun View.action(op: Op,text: String="",target: Int=-1)=Request(op,id=id,revision=revision,text=text,target=target)
    @Test fun wholeGameWithSilentPlayer() {
        val request=Request(Op.START,categories=setOf("places"),nickname="Żuk")
        var v=send(request).view!!
        assertEquals(v,send(request).view)
        assertEquals(1,store.state.budget)
        var sequence=0
        while (!v.phase.closed) {
            assertTrue(sequence++ < 50)
            val r=when {
                v.phase==Phase.REVEAL -> v.action(Op.READY)
                v.phase.clue && v.turn==v.me -> v.action(Op.SEND,"mój $sequence")
                v.phase.ballot && !v.voted -> v.action(Op.VOTE,target=(v.me+1)%3)
                else -> { time+=v.wakeMs; v.action(Op.STEP) }
            }
            val reply=send(r)
            assertNull(reply.error)
            assertEquals(reply,send(r))
            v=reply.view!!
        }
        assertEquals(Phase.DONE,v.phase)
        val score = assertNotNull(store.state.account.score)
        assertEquals("Żuk", score.nickname)
        assertEquals(v.result!!.pointsFor(v.me), score.total)
        assertEquals(score.total, score.weekly)
        assertEquals(6,v.result!!.votes.size)
        assertEquals(4,v.lines.count { it.phase==Phase.TALK })
        assertEquals(14,fake.inputs.size)
        assertEquals(1,store.state.account.free)
        assertEquals(2,v.left)
        assertNull(send(v.action(Op.QUIT)).view)
        assertNull(send(Request(Op.RESUME)).view)
        assertEquals(1,store.state.account.free)
    }
    @Test fun onlyAllowlistedDebugPlayerSkipsPersonalLimits() {
        val service = Session(store, fake, Random(23), catalogs(), 20, debugPlayer="owner") { time }
        store.state = Snapshot(Account(free=3,day="1970-01-01",month="1970-01",daily=10,monthly=60))
        val r = Request(Op.START, categories=setOf("places"))
        assertEquals("limit", service.handle("owner",r,true).error)
        assertEquals("limit", service.handle("other",r,true,true).error)
        assertEquals("limit", service.handle("other",r,false,true).error)
        val intro = service.handle("owner",r,true,true).view!!
        assertNull(intro.left)
        time += intro.wakeMs
        val reveal = service.handle("owner",intro.action(Op.STEP),null,true).view!!
        assertEquals(Phase.FIRST, service.handle("owner",reveal.action(Op.READY),null,true).view!!.phase)
        assertEquals(10, store.state.account.daily)
        assertEquals(60, store.state.account.monthly)
        store.state = Snapshot(Account(), budget=20)
        assertEquals("limit", service.handle("owner",r,true,true).error)
    }

    @Test fun anonymousProfileSurvivesRenameAndWeekChange() {
        val start = Request(Op.START, categories=setOf("places"), nickname="Ola")
        val intro = assertNotNull(send(start).view)
        val profile = assertNotNull(store.state.account.score)
        assertEquals("Ola", profile.nickname)
        assertEquals(0, profile.total)
        val game = store.state.account.game!!.copy(phase=Phase.TALK,me=0,spy=0)
        store.state = store.state.copy(account=store.state.account.copy(game=game))
        send(intro.action(Op.GUESS, game.word))
        send(Request(Op.START, categories=setOf("places"), nickname="Ola2"))
        assertEquals(profile.copy(nickname="Ola2", weekly=2, total=2), store.state.account.score)
        time += 7 * 86400000L
        send(Request(Op.START, categories=setOf("places"), nickname="Ola2"))
        assertEquals(profile.player, store.state.account.score!!.player)
        assertEquals(2, store.state.account.score!!.total)
        assertEquals(0, store.state.account.score!!.weekly)
    }

    @Test fun earlyGuessScoresOnce() {
        val game = Match.start("id","cat","Foka",0,Random(9)).copy(phase=Phase.TALK,me=0,spy=0)
        store.state = Snapshot(Account(game=game, nickname="Test"))
        val request = game.view(0).action(Op.GUESS,"foka")
        val reply = send(request)
        assertTrue(reply.view!!.result!!.spyWon)
        assertEquals(reply, send(request))
        assertEquals(2, store.state.account.score!!.total)
        assertEquals(2, store.state.account.score!!.weekly)
    }

    @Test fun leaderboardIsReadOnlyAndUsesWarsawMonday() {
        val monday = java.time.Instant.parse("2026-12-20T23:00:00Z").toEpochMilli()
        assertEquals("2026-12-14", weekOf(monday - 1))
        assertEquals("2026-12-21", weekOf(monday))
        val before = store.state
        assertTrue(send(Request(Op.RANKS, weekly = true)).rankings!!.rows.isEmpty())
        assertFailsWith<IllegalArgumentException> { send(Request(Op.RANKS, cursor = "../")) }
        assertEquals(before, store.state)
    }

    @Test fun failureRefundsOnlyOnce() {
        var calls = 0
        val offline = Session(store, AiBotService { calls++; error("timeout") }, Random(3), catalogs(), 20) { time }
        var v = send(Request(Op.START, categories=setOf("places"))).view!!
        time += v.wakeMs
        v = send(v.action(Op.STEP)).view!!
        v = send(v.action(Op.READY)).view!!
        if (v.turn == v.me) v = send(v.action(Op.SEND, "mój trop")).view!!
        time += v.wakeMs
        val step = v.action(Op.STEP)
        repeat(2) {
            val result = offline.handle("uid", step)
            assertEquals(Phase.ABORTED, result.view?.phase)
            assertEquals(3, result.view?.left)
        }
        assertEquals(1, calls)
        assertEquals(1, store.state.budget)
    }
    @Test fun premiumCaps() {
        val today = Account().reset(time)
        for (blocked in listOf(today.copy(daily=10), today.copy(monthly=60))) {
            store.state = Snapshot(blocked, premium=true)
            assertEquals("limit", send(Request(Op.START,categories=setOf("food"))).error)
            assertEquals(0, store.state.budget)
        }
    }
    @Test fun quotaAndCategories() {
        assertEquals("category",send(Request(Op.START,categories=setOf("food"))).error)
        store.state=Snapshot(Account(free=3))
        assertEquals("limit",send(Request(Op.START,categories=setOf("places"))).error)
        store.state=Snapshot(Account(free=3),premium=true)
        assertNotNull(send(Request(Op.START,categories=setOf("food"))).view)
        val loadedCatalog = catalog()
        assertEquals(16, loadedCatalog.size)
        assertTrue("adult" in loadedCatalog)
        assertTrue("flirt" in loadedCatalog)
        assertFalse("sex" in loadedCatalog)
    }
    @Test fun protectsSpyAndRejectsBadSchema() {
        val m=Match.start("id","Zawody","Dentysta",0,Random(9)).copy(me=0,spy=1,phase=Phase.TALK)
        val p=m.perspective(1)
        assertTrue(safeForSpy(payload(p),m.word))
        assertFalse(safeForSpy(payload(p.copy(history=listOf(Line(0,Phase.TALK,"Ｄent-ysta")))),m.word))
        assertFalse(safeForSpy(payload(m.perspective(2)),m.word))
        assertFails { parseMove("""{"status":"incomplete"}""") }
        val result=parseMove("""{"status":"completed","output":[{"type":"message","content":[{"type":"output_text","text":"{\"text\":\"Fotel\",\"target\":-1}"}]}]}""")
        assertEquals(Decision("Fotel",-1),result)
    }

    @Test fun addressedBotReceivesQuestionAndStopsAfterTwoReplies() {
        var m = Match.start("id","Zawody","Dentysta",0,Random(9))
            .copy(me=0,spy=1,phase=Phase.TALK,deadline=45000)
        val question = m.seats[2].alias + ", czemu fotel?"
        m = m.move(0,question,-1,1000)
        assertEquals(2,m.speaker())
        assertEquals(question,m.perspective(2).history.last().text)
        m = m.move(2,"Bo się rozkłada",-1,3000)
        m = m.move(0,question + " A dokładniej?",-1,5100)
        assertEquals(2,m.speaker())
        m = m.move(2,"I ma lampę",-1,7100)
        assertEquals(1,m.speaker())
        assertFails { m.move(1,"I ma lampę",-1,8000) }
        m = m.move(1,"A co z tym szkliwem?",-1,10000)
        m = m.move(1,"Dla mnie to jasne",-1,22000)
        assertNull(m.speaker())
    }

    @Test fun guessingRequestDoesNotDependOnSecret() {
        val history = listOf(Line(0,Phase.FIRST,"Fotel"),Line(2,Phase.SECOND,"Szkliwo"))
        val m = Match.start("id","Zawody","Dentysta",0,Random(1))
            .copy(me=0,spy=1,phase=Phase.GUESS,lines=history)
        val body = payload(m.perspective(1))
        assertTrue("Szkliwo" in body)
        assertEquals(body,payload(m.copy(word="Lekarz").perspective(1)))
        for (word in pilotWords.values.flatten()) for (phase in Phase.entries.filter { it.clue || it.chat || it.ballot || it == Phase.GUESS }) {
            val p = m.copy(word=word,phase=phase).perspective(1)
            assertNull(p.card)
            assertTrue(safeForSpy(payload(p),word),word)
        }
    }

    @Test fun reasoningEnablesForClueEvaluationAndDefenseOffsetsMismatch() {
        val m = Match.start("id", "Zwierzęta", "Żubr", 0, Random(1)).copy(me = 0, spy = 1)
        val opening = payload(m.copy(phase = Phase.FIRST, lines = emptyList()).perspective(2))
        assertTrue("\"effort\":\"none\"" in opening)
        val afterClue = payload(m.copy(phase = Phase.FIRST, lines = listOf(Line(0, Phase.FIRST, "Pekao SA"))).perspective(2))
        assertTrue("\"effort\":\"low\"" in afterClue)
        val voting = payload(m.copy(phase = Phase.VOTE, lines = listOf(Line(0, Phase.FIRST, "Pekao SA"))).perspective(2))
        assertTrue("\"effort\":\"low\"" in voting)

        val defendedMatch = m.copy(
            phase = Phase.VOTE,
            lines = listOf(
                Line(0, Phase.FIRST, "Pekao SA"),
                Line(0, Phase.TALK, "Bank ma to zwierzę w logo"),
            ),
        )
        val mind = Mind(
            through = 2,
            evidence = listOf(
                Evidence(0, "mismatch", 80),
                Evidence(1, "defense", 80),
            ),
        )
        assertTrue(mind.suspicion(defendedMatch, 2).getValue(0) < 50)
    }

    @Test fun languageGuardCatchesMidGameLanguageSwitches() {
        assertTrue(session.matchesLanguage("Pekao SA ma to zwierzę w logo, więc trop pasuje.", "pl", Phase.TALK))
        assertFalse(session.matchesLanguage("That clue seems way too broad and suspicious.", "pl", Phase.TALK))
        assertFalse(session.matchesLanguage("To hasło jest zbyt ogólne i nie pasuje.", "en", Phase.VOTE))
        assertTrue(session.matchesLanguage("That clue feels too broad compared to the first round.", "en", Phase.VOTE))
        assertFalse(session.matchesLanguage("Ten trop brzmi podejrzanie.", "uk", Phase.TALK))
        assertTrue(session.matchesLanguage("Ця підказка звучить надто загально.", "uk", Phase.TALK))
        assertFalse(session.matchesLanguage("This looks suspicious.", "ar", Phase.TALK))
        assertTrue(session.matchesLanguage("هذا التلميح عام جداً ومريب.", "ar", Phase.TALK))
        assertFalse(session.matchesLanguage("This looks suspicious.", "el", Phase.TALK))
        assertTrue(session.matchesLanguage("Αυτή η ένδειξη φαίνεται πολύ γενική.", "el", Phase.TALK))
    }

    @Test fun deleteRequiresVerifiedIdentityAndNeverAcceptsTargetUid() {
        val http = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1",0),0)
        val targets = mutableListOf<String>()
        http.installGame(session, { auth, check ->
            require(auth == "Bearer guest" && check == "attested")
            "verified"
        }, { _, _ -> error("no billing") }, deleteAccount = {
            targets += it
            if (targets.size == 1) error("storage failed")
        })
        http.start()
        try {
            val client = java.net.http.HttpClient.newHttpClient()
            fun post(body: String, check: String = "attested"): String {
                val req = java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://127.0.0.1:${http.address.port}/v1/game"))
                    .header("Authorization","Bearer guest").header("X-Firebase-AppCheck",check)
                    .POST(java.net.http.HttpRequest.BodyPublishers.ofString(body)).build()
                return client.send(req,java.net.http.HttpResponse.BodyHandlers.ofString()).body()
            }
            val action = """{"op":"DELETE_ACCOUNT"}"""
            assertTrue(post(action, "bad").contains("identity"))
            assertTrue(post("""{"op":"DELETE_ACCOUNT","uid":"other"}""").contains("invalid"))
            assertTrue(targets.isEmpty())
            assertTrue(post(action).contains("unavailable"))
            assertEquals("""{"deleted":true}""", post(action))
            assertEquals(listOf("verified", "verified"), targets)
        } finally { http.stop(0) }
    }

    @Test fun loopbackGameUsesRealHttpHandler() {
        val http = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1",0),0)
        http.installGame(session,{ auth, check ->
            require(auth == "Bearer test" && check == "attested")
            "uid"
        },{ _,_ -> false })
        http.start()
        try {
            val client = java.net.http.HttpClient.newHttpClient()
            fun post(action: Request, check: String = "attested"): java.net.http.HttpResponse<String> {
                val req = java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://127.0.0.1:${http.address.port}/v1/game"))
                    .header("Authorization","Bearer test").header("X-Firebase-AppCheck",check)
                    .POST(java.net.http.HttpRequest.BodyPublishers.ofString(kotlinx.serialization.json.Json.encodeToString(action))).build()
                return client.send(req,java.net.http.HttpResponse.BodyHandlers.ofString())
            }
            val start = Request(Op.START,categories=setOf("places"))
            assertEquals(401,post(start,"invalid").statusCode())
            var action = start
            repeat(50) {
                val response = post(action)
                assertEquals(200,response.statusCode())
                val v = kotlinx.serialization.json.Json.decodeFromString<Reply>(response.body()).view!!
                if (v.phase == Phase.DONE) return
                assertFalse(v.phase.closed)
                if (v.phase == Phase.INTRO) assertNull(v.myWord)
                action = when {
                    v.phase == Phase.REVEAL -> v.action(Op.READY)
                    v.phase.clue && v.turn == v.me -> v.action(Op.SEND,"mój $it")
                    v.phase.ballot && !v.voted -> v.action(Op.VOTE,target=(v.me+1)%3)
                    else -> { time += v.wakeMs; v.action(Op.STEP) }
                }
            }
            fail("unfinished")
        } finally { http.stop(0) }
    }
}
