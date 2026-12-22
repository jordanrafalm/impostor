package com.impostor.app

import com.impostor.domain.online.ONLINE_INTRO_MS
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JoiningTimelineTest {
    @Test fun randomJoinScheduleStaysWithinRequestedBounds() {
        val random = Random(42)
        repeat(200) {
            val schedule = randomJoinSchedule(random)
            assertEquals(2, schedule.opponentAppearAtMs.size)
            val first = schedule.opponentAppearAtMs[0]
            val second = schedule.opponentAppearAtMs[1]
            val delta = second - first
            assertTrue(first in 1_000L..4_000L, "first=$first")
            assertTrue(delta in 1_000L..3_000L, "delta=$delta")
            assertEquals(second + 1_000L, schedule.totalMs)
            assertTrue(schedule.totalMs >= ONLINE_INTRO_MS)
            assertEquals(0, schedule.joinedCount(first - 1))
            assertEquals(1, schedule.joinedCount(first))
            assertEquals(1, schedule.joinedCount(second - 1))
            assertEquals(2, schedule.joinedCount(second))
        }
    }
}
