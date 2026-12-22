package com.impostor.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class FireworksBackdropTest {
    @Test
    fun `should detect New Years Eve only on December 31`() {
        assertTrue(isNewYearsEve(LocalMoment(year = 2026, month = 12, day = 31, hour = 0, isoDayOfWeek = 4)))
        assertTrue(isNewYearsEve(LocalMoment(year = 2026, month = 12, day = 31, hour = 23, isoDayOfWeek = 4)))

        assertFalse(isNewYearsEve(LocalMoment(year = 2026, month = 12, day = 30, hour = 23, isoDayOfWeek = 3)))
        assertFalse(isNewYearsEve(LocalMoment(year = 2027, month = 1, day = 1, hour = 0, isoDayOfWeek = 5)))
        assertFalse(isNewYearsEve(LocalMoment(year = 2026, month = 12, day = 22, hour = 12, isoDayOfWeek = 2)))
        assertFalse(isNewYearsEve(LocalMoment(year = 2026, month = 7, day = 31, hour = 20, isoDayOfWeek = 5)))
    }

    @Test
    fun `should spawn rockets across different sky positions within bounds`() {
        val random = Random(42)
        val rockets = List(40) { index ->
            spawnFireworkRocket(createdAtSec = index * 0.5f, random = random)
        }

        assertTrue(rockets.all { it.targetX in 0.14f..0.86f })
        assertTrue(rockets.all { it.targetY in 0.12f..0.52f })
        assertTrue(rockets.all { it.sparks.isNotEmpty() })
        assertTrue(rockets.all { it.launchDurationSec > 0f && it.burstDurationSec > 0f })

        val distinctPatterns = rockets.map { it.pattern }.toSet()
        assertEquals(FireworkPattern.entries.toSet(), distinctPatterns)

        val xSpread = rockets.maxOf { it.targetX } - rockets.minOf { it.targetX }
        val ySpread = rockets.maxOf { it.targetY } - rockets.minOf { it.targetY }
        assertTrue(xSpread > 0.5f)
        assertTrue(ySpread > 0.25f)
    }

    @Test
    fun `should animate rocket launch from bottom edge to burst target`() {
        val start = launchPosition(startX = 0.45f, targetX = 0.5f, targetY = 0.25f, progress = 0f)
        val mid = launchPosition(startX = 0.45f, targetX = 0.5f, targetY = 0.25f, progress = 0.5f)
        val end = launchPosition(startX = 0.45f, targetX = 0.5f, targetY = 0.25f, progress = 1f)

        assertTrue(abs(start.x - 0.45f) < 0.001f)
        assertTrue(abs(start.y - 1.02f) < 0.001f)
        assertTrue(mid.y < start.y && mid.y > end.y)
        assertTrue(abs(end.x - 0.5f) < 0.001f)
        assertTrue(abs(end.y - 0.25f) < 0.001f)
    }

    @Test
    fun `should expand spark outward and apply downward gravity`() {
        val spark = FireworkSpark(
            angleRad = 0f,
            speed = 0.25f,
            color = Color.White,
            radiusDp = 2f,
            gravity = 0.15f,
            drag = 1.5f,
            twinklePhase = 0f,
        )

        assertEquals(Offset.Zero, sparkDisplacement(spark, 0f))

        val early = sparkDisplacement(spark, 0.3f)
        val late = sparkDisplacement(spark, 1.0f)

        assertTrue(early.x > 0f)
        assertTrue(late.x > early.x)
        assertTrue(late.y > early.y)
    }
}
