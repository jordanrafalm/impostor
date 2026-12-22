package com.impostor.server

import com.impostor.domain.online.*
import kotlin.random.Random
import kotlin.test.*
import kotlinx.serialization.json.Json

class CharactersTest {
    private val random = Random(501)
    private val request = Request(Op.START, categories = setOf("places"), cast = true, nickname = "Kuba")
    private val game = Match.start("a", "Zawody", "Dentysta", 0, random).copy(me=0, spy=1, phase=Phase.TALK)
    private val party = drawParty(game,request,null,random)

    @Test fun profilesAndNamesRespectBothOptIns() {
        val all = mutableSetOf<String>()
        repeat(600) { i ->
            val r = request.copy(adult=i%3!=0, flirt=i%2==0, innuendo=i%5!=0)
            val group = drawParty(game,r,null,random)
            assertEquals(2,group.profiles.values.map { it.primary }.distinct().size)
            val table = group.seat(game,null,r.nickname,random)
            assertEquals(3,table.seats.map { it.alias }.distinct().size)
            assertTrue(table.seats.none { it.alias == "Kuba" })
            group.profiles.forEach { (seat, profile) ->
                assertEquals(characters.getValue(profile.primary).name, table.seats[seat].alias)
            }
            group.profiles.values.forEach {
                all.add(it.primary)
                assertEquals(19,it.traits.size)
                assertTrue(it.traits.values.all { n -> n in 0..100 })
                assertTrue(it.age in 21..65)
                val profiles = listOf(it.primary,it.secondary)
                if (!r.adult || !r.flirt) { assertFalse("FLIRTY" in profiles); assertEquals(0,it["flirt"]) }
                if (!r.adult || !r.innuendo) { assertFalse("DIRTY_MIND" in profiles); assertEquals(0,it["sexualInnuendo"]) }
            }
        }
        assertEquals(characters.keys,all)
    }

    @Test fun allSupportedLocalesLoadCatalogsAndStartOnlineGame() {
        val allCatalogs = catalogs()
        assertEquals(supportedLocales.toSet(), allCatalogs.keys)
        for (locale in supportedLocales) {
            val pool = allCatalogs.getValue(locale)
            assertTrue(pool.isNotEmpty(), "Empty catalog for $locale")
            assertTrue("places" in pool, "Missing places in $locale")
            var state = Snapshot(Account())
            val db = object : Store {
                override fun read(uid: String, now: Long) = state
                override fun save(uid: String, before: Snapshot, after: Account, reserve: Boolean): Boolean {
                    state = Snapshot(after)
                    return true
                }
            }
            val session = Session(db, AiBotService { Decision("clue", -1) }, Random(42), allCatalogs, 100) { 0L }
            val reply = session.handle(
                "u-$locale",
                Request(Op.START, categories = setOf("places"), locale = locale, cast = true),
                verified = false,
            )
            assertNull(reply.error, "Failed to start $locale: ${reply.error}")
            assertNotNull(reply.view, "Missing view for $locale")
            assertEquals(locale, state.account.locale)
            assertEquals(locale, state.account.party?.locale)
        }
    }

    @Test fun abortRecordsReasonAndAcceptsErrorReport() {
        var now = 0L
        var state = Snapshot(Account())
        val reports = mutableListOf<ErrorReport>()
        val db = object : Store {
            override fun read(uid: String, now: Long) = state
            override fun save(uid: String, before: Snapshot, after: Account, reserve: Boolean): Boolean {
                state = Snapshot(after)
                return true
            }
            override fun reportError(report: ErrorReport): Boolean {
                reports += report
                return true
            }
        }
        val session = Session(db, AiBotService { throw IllegalStateException("ai_http_502") }, Random(7), catalogs(), 100) { now }
        var v = assertNotNull(session.handle("u", Request(Op.START, categories = setOf("places"), cast = true), false).view)
        now += v.wakeMs
        v = assertNotNull(session.handle("u", Request(Op.STEP, id = v.id, revision = v.revision), false).view)
        v = assertNotNull(session.handle("u", Request(Op.READY, id = v.id, revision = v.revision), false).view)
        while (!v.phase.closed) {
            if (v.turn == v.me) {
                v = assertNotNull(session.handle("u", Request(Op.SEND, id = v.id, revision = v.revision, text = "trop"), false).view)
            } else {
                now += v.wakeMs
                v = assertNotNull(session.handle("u", Request(Op.STEP, id = v.id, revision = v.revision), false).view)
            }
        }
        assertEquals(Phase.ABORTED, v.phase)
        assertTrue(v.abortCode.startsWith("ai_http_502_"), "Unexpected abortCode: ${v.abortCode}")
        val reported = session.handle("u", Request(Op.REPORT, id = v.id, revision = v.revision, text = "locale=pl rev=${v.revision}"), false)
        assertNull(reported.error)
        assertEquals(1, reports.size)
        assertEquals(v.abortCode, reports.single().abortCode)
        assertEquals("locale=pl rev=${v.revision}", reports.single().clientInfo)
    }

    @Test fun fixedNameSkipsCharacterMatchingPlayerNickname() {
        val collision = request.copy(nickname = "Olek", adult = true, flirt = true, innuendo = true)
        repeat(100) {
            val group = drawParty(game, collision, null, random)
            val table = group.seat(game, null, collision.nickname, random)
            assertTrue(group.profiles.values.none { it.primary == "GOOFY" })
            assertTrue(table.seats.none { normalized(it.alias) == normalized("Olek") })
            group.profiles.forEach { (seat, profile) ->
                assertEquals(characters.getValue(profile.primary).name, table.seats[seat].alias)
            }
        }
    }

    @Test fun spyReceivesOnlyPublicInformationAndOwnEvidence() {
        val m=game.copy(lines=listOf(Line(0,Phase.FIRST,"Fotel"),Line(2,Phase.FIRST,"Stres")))
        val input=party.input(m,1,"Kuba")
        val updated=party.accept(m,1,Decision("ok",-1,hypotheses=listOf(Hypothesis("Dentysta",98,listOf(0,1)))),input)
        val p=updated.input(m,1,"Kuba")
        assertTrue(safeForSpy(payload(p),m.word))
        assertEquals(payload(p),payload(updated.input(m.copy(word="Lekarz",votes=listOf(Vote(2,1,"Ukryty",Phase.VOTE))),1,"Kuba")))
        assertEquals(party.input(m,2,"Kuba"),updated.input(m,2,"Kuba"))
        assertTrue(party.accept(m,1,Decision("ok",-1,evidence=listOf(Evidence(2,"fit",99))),input).memories.getValue(1).evidence.isEmpty())
        assertEquals(updated,Json.decodeFromString<Party>(Json.encodeToString(updated)))
        assertFalse(party.compatible(m.copy(word="Hasło")))
        assertTrue(party.compatible(m))
    }

    @Test fun priorEvidenceIsImmutableAndNewGameClearsMemory() {
        val m=game.copy(lines=listOf(Line(0,Phase.FIRST,"Lusterko"),Line(1,Phase.FIRST,"Ludzie")))
        val input=party.input(m,2,"Kuba")
        val decision=Decision("ok",-1,evidence=listOf(Evidence(0,"fit",90),Evidence(1,"broad",90)))
        val updated=party.accept(m,2,decision,input)
        val mind=updated.memories.getValue(2)
        assertTrue(mind.suspicion(m,2).getValue(1)>70)
        assertEquals(mind,updated.accept(m,2,decision,input).memories[2])
        assertEquals(independence(m.lines,0),independence(m.lines + Line(2,Phase.FIRST,"Lampa"),0))
        val next=updated.next(m,request)
        assertEquals(party.profiles,next.profiles)
        assertTrue(next.memories.isEmpty())
    }

    @Test fun civilianDefenseOvercomesEarlyMismatchAndPressureDoesNotPenalize() {
        val m = game.copy(lines = listOf(
            Line(0, Phase.FIRST, "Biel"),
            Line(1, Phase.FIRST, "Praca"),
            Line(0, Phase.TALK, "Chodziło o fartuch i zęby, a rywal dał ogólnik"),
        ))
        val mind = Mind(evidence = listOf(
            Evidence(0, "mismatch", 80),
            Evidence(0, "pressure", 90),
            Evidence(0, "defense", 90),
            Evidence(1, "broad", 80),
        ))
        val suspicion = mind.suspicion(m, 2)
        assertTrue(suspicion.getValue(1) > suspicion.getValue(0), "Expected spy (1) more suspicious than defended civilian (0): $suspicion")
    }

    @Test fun liveProtocolWithStubFromStartThroughRematch() {
        var now=0L
        var state=Snapshot(Account())
        val db=object : Store {
            override fun read(uid:String,now:Long)=state
            override fun save(uid:String,before:Snapshot,after:Account,reserve:Boolean):Boolean {
                if (before!=state) return false
                state=Snapshot(Json.decodeFromString<Account>(Json.encodeToString(after)))
                return true
            }
        }
        val session=Session(db,AiBotService { p ->
            assertFalse("KubaPrivate" in payload(p))
            Decision("detal "+p.events.size,(p.actor+1)%3,win="Brawo",loss="Trudno")
        },random,catalogs(),500) { now }
        fun call(r:Request):View {
            val reply=session.handle("test",r,true)
            assertNull(reply.error)
            assertFalse("primary" in Json.encodeToString(reply))
            return assertNotNull(reply.view)
        }
        val start=request.copy(nickname="KubaPrivate",adult=true,flirt=true,innuendo=true)
        var v=call(start)
        val before=state.account.party!!.profiles
        assertTrue(v.flirt && v.innuendo)
        v=call(Request(Op.STEP,id=v.id,neutral=true))
        assertFalse(v.flirt || v.innuendo)
        var steps=0
        while(!v.phase.closed) {
            assertTrue(steps++<45)
            fun act(op:Op,text:String="",target:Int=-1)=Request(op,id=v.id,revision=v.revision,text=text,target=target)
            v=call(when {
                v.phase==Phase.REVEAL -> act(Op.READY)
                v.phase.clue && v.turn==v.me -> act(Op.SEND,"rzecz $steps")
                v.phase.ballot && !v.voted -> act(Op.VOTE,target=(v.me+1)%3)
                else -> { now+=v.wakeMs; act(Op.STEP) }
            })
        }
        assertEquals(Phase.DONE,v.phase)
        assertEquals(2,v.result!!.reactions.count { it.isNotBlank() })
        assertTrue(state.account.calls<=15)
        val replay=start.copy(key=random.nextBytes(16).toHexString(),id=v.id,revision=v.revision,rematch=true)
        val intro=call(replay)
        assertEquals(intro,call(replay))
        assertNotEquals(v.id,intro.id)
        assertEquals(v.seats,intro.seats)
        assertFalse(intro.flirt || intro.innuendo)
        assertEquals(before,state.account.party!!.profiles)
        assertTrue(state.account.party!!.memories.isEmpty())
        assertTrue(intro.lines.isEmpty())
    }
}
