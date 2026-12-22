package com.impostor.domain.online

import kotlin.random.Random
import kotlin.test.*

class OnlineTest {
    @Test fun introEndsAfterFullJoiningAnimation() {
        val match = Match.start("m", "cat", "word", 100, Random(1))
        assertEquals(ONLINE_INTRO_MS, match.view(100).wakeMs)
        assertEquals(Phase.INTRO, match.expire(100 + ONLINE_INTRO_MS - 1).phase)
        assertEquals(Phase.REVEAL, match.expire(100 + ONLINE_INTRO_MS).phase)
    }

    private val base = Match.start("m","Zawody","Dentysta",0,Random(9)).copy(
        me=0,spy=2,order=listOf(0,1,2),phase=Phase.REVEAL,deadline=60000)

    @Test fun pointsFollowPersonalVoteAndSpyResult() {
        val caught = base.copy(phase=Phase.VOTE).move(0,"",2,0).move(1,"",2,1).move(2,"",1,2)
        val win = caught.move(2,"Dentysta",-1,3).view(3).result!!
        assertEquals(1, win.pointsFor(0))
        assertEquals(2, win.pointsFor(2))
        assertEquals(0, caught.move(2,"Foka",-1,3).view(3).result!!.pointsFor(2))
        val hidden = base.copy(phase=Phase.VOTE).move(0,"",1,0).move(1,"",2,1).move(2,"",1,2)
            .view(3).result!!
        assertEquals(2, hidden.pointsFor(2))
        assertEquals(0, hidden.pointsFor(0))
        assertEquals(1, hidden.pointsFor(1))
        val second = win.copy(votes=win.votes + Vote(0,1,"",Phase.REVOTE))
        assertEquals(0, second.pointsFor(0))
        assertEquals(0, second.pointsFor(1))
    }

    @Test fun earlyGuessIsPrivateAndFinal() {
        val talk = base.copy(phase=Phase.TALK, me=2)
        val done = talk.guessDuringDiscussion("Dentysta",1)
        assertEquals(Phase.DONE,done.phase)
        assertTrue(done.lines.isEmpty())
        assertTrue(done.spyWon)
        assertFalse(talk.guessDuringDiscussion("Foka",1).spyWon)
        assertFailsWith<IllegalArgumentException> { done.guessDuringDiscussion("Dentysta",2) }
        assertFailsWith<IllegalArgumentException> { talk.copy(me=0).guessDuringDiscussion("Dentysta",1) }
        assertFailsWith<IllegalArgumentException> { talk.guessDuringDiscussion("Dentysta",talk.deadline) }
        assertFailsWith<IllegalArgumentException> { talk.guessDuringDiscussion("a,b",1) }
    }

    @Test fun rotationAndTimeout() {
        var m = base.ready(0)
        val seen = mutableListOf<Int>()
        for (i in 0..5) {
            val seat = m.turn!!
            seen += seat
            m = if (i==0) m.expire(20000) else m.move(seat,"trop $i",-1,20000L+i)
        }
        assertEquals(listOf(0,1,2,1,2,0),seen)
        assertEquals("",m.lines.first().text)
        assertEquals(Phase.TALK,m.phase)
        assertEquals(45000,m.view(20005).remainingMs)
        assertEquals(Phase.VOTE,m.expire(65005).phase)
    }
    @Test fun allVotesAndSecondTie() {
        for (x in listOf(1,2)) for (y in listOf(0,2)) for (z in listOf(0,1)) {
            var m = base.copy(phase=Phase.VOTE)
            fun ballot() { m = m.move(0,"",x,0).move(1,"powód",y,1).move(2,"powód",z,2) }
            ballot()
            when {
                setOf(x,y,z).size == 3 -> {
                    assertEquals(Phase.EXTRA,m.phase)
                    m=m.expire(m.deadline)
                    assertEquals(Phase.REVOTE,m.phase)
                    ballot()
                    assertEquals(Phase.DONE,m.phase)
                    assertTrue(m.spyWon)
                }
                x==2 && y==2 -> {
                    assertEquals(Phase.GUESS,m.phase)
                    assertTrue(m.move(2,"dentysat",-1,3).spyWon)
                    assertFalse(m.move(2,"lekarz",-1,3).spyWon)
                    val skipped = m.move(2,"",-1,3)
                    assertEquals(Phase.DONE,skipped.phase)
                    assertFalse(skipped.spyWon)
                    assertNull(skipped.guess)
                }
                else -> assertTrue(m.spyWon)
            }
        }
    }
    @Test fun rejectsCheating() {
        val m=base.ready(0)
        for (bad in listOf("den-ty sta","raz dwa trzy cztery","","😇")) {
            assertFailsWith<IllegalArgumentException> { m.move(0,bad,-1,1) }
        }
        val next=m.move(0,"Fotel",-1,1)
        assertFailsWith<IllegalArgumentException> { next.move(1,"FOTEL!",-1,2) }
        assertFailsWith<IllegalArgumentException> { next.move(0,"Kaktus",-1,2) }
        val ballot=base.copy(phase=Phase.VOTE)
        assertFailsWith<IllegalArgumentException> { ballot.move(0,"",0,3) }
        assertFailsWith<IllegalArgumentException> { ballot.move(0,"",1,3).move(0,"",2,4) }
        assertFalse(matchesAnswer("kot","koc"))
        assertFalse(matchesAnswer("Dentysta","dentysat",setOf("dentysat")))
        assertTrue(leaksSecret("Biblioteka","pasuje do biblioteki"))
        assertTrue(leaksSecret("Chirurg","mniej do chirurga"))
        assertTrue(leaksSecret("Pustynia","piasek na pustyni"))
        assertTrue(leaksSecret("Dentysta","byłem u dentyście"))
        assertTrue(leaksSecret("Foka","widziałem fokę"))
        assertFalse(leaksSecret("Foka","fokus na grę"))
        assertFalse(leaksSecret("Biblioteka","czytelnia i regały"))
    }
    @Test fun projectionIsIndependent() {
        val m=base.copy(phase=Phase.VOTE)
        assertEquals(m.perspective(2),m.copy(word="Kasjer").perspective(2))
        assertEquals(m.perspective(1),m.copy(spy=0).perspective(1))
        assertEquals(m.perspective(1),m.move(0,"",2,0).perspective(1))
        assertNull(m.copy(spy=0).view(0).myWord)
        assertNull(m.move(1,"powód",2,0).view(0).result)
        assertEquals(m.perspective(1),m.copy(me=2).perspective(1))
    }
    @Test fun lottery() {
        val random=Random(72)
        val counts=IntArray(3)
        repeat(30000) { counts[Match.start("id","cat","word",0,random).spy]++ }
        assertTrue(counts.all { it in 9700..10300 })
    }
}
