package com.impostor.data

import com.impostor.data.online.Practice
import com.impostor.domain.Prompt
import com.impostor.domain.online.*
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import kotlin.test.*

class PracticeTest {
    @Test fun pilotGamesReachResultsWithoutNetwork() = runBlocking {
        for ((category, words) in pilotWords) for ((index, word) in words.withIndex()) {
            var time = 0L
            val game = Practice(listOf(Prompt("test", category, word)), mapOf(category to category),
                { time }, Random(index))
            var v = game.execute(Request(Op.START, categories = setOf(category))).view!!
            var count = 0
            while (!v.phase.closed) {
                assertTrue(++count < 60, word)
                val op = if (v.phase == Phase.REVEAL) Op.READY else Op.STEP
                if (op == Op.STEP) time += v.wakeMs
                v = game.execute(Request(op, id = v.id, revision = v.revision)).view!!
            }
            assertEquals(Phase.DONE, v.phase, word)
            assertEquals(word, v.result?.word)
            assertNull(game.execute(Request(Op.QUIT, id = v.id)).view)
        }
    }
}
