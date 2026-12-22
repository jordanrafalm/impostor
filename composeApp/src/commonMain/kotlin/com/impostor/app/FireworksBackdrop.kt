package com.impostor.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

internal const val MANUAL_FIREWORKS_DURATION_MILLIS = 14_000L
private const val MAX_CONCURRENT_ROCKETS = 7
private const val MIN_SPAWN_INTERVAL_SEC = 0.65f
private const val MAX_SPAWN_INTERVAL_SEC = 1.35f

internal fun isNewYearsEve(moment: LocalMoment): Boolean =
    moment.month == 12 && moment.day == 31

internal enum class FireworkPattern {
    CHRYSANTHEMUM,
    RING,
    WILLOW,
    STARBURST,
}

internal data class FireworkSpark(
    val angleRad: Float,
    val speed: Float,
    val color: Color,
    val radiusDp: Float,
    val gravity: Float,
    val drag: Float,
    val twinklePhase: Float,
)

internal data class FireworkRocket(
    val createdAtSec: Float,
    val launchDurationSec: Float,
    val burstDurationSec: Float,
    val startX: Float,
    val targetX: Float,
    val targetY: Float,
    val pattern: FireworkPattern,
    val primaryColor: Color,
    val sparks: List<FireworkSpark>,
) {
    val totalDurationSec: Float get() = launchDurationSec + burstDurationSec
}

private val FireworkPalettes = listOf(
    listOf(Color(0xFFFFD166), Color(0xFFFFF3B0), Color(0xFFFF9F1C)), // Champagne gold
    listOf(Color(0xFF00E5FF), Color(0xFF7FD4FF), Color(0xFFE0FBFC)), // Frost cyan
    listOf(Color(0xFFFF4D8D), Color(0xFFFF85B3), Color(0xFFC77DFF)), // Rose violet
    listOf(Color(0xFF2EC4B6), Color(0xFF80FFDB), Color(0xFFFFE66D)), // Mint & gold
    listOf(Color(0xFFFF595E), Color(0xFFFF924C), Color(0xFFFFCA3A)), // Coral amber
)

internal fun spawnFireworkRocket(
    createdAtSec: Float,
    random: Random = Random,
    preferredXRange: ClosedFloatingPointRange<Float> = 0.14f..0.86f,
    preferredYRange: ClosedFloatingPointRange<Float> = 0.12f..0.52f,
): FireworkRocket {
    val targetX = random.nextFloatIn(preferredXRange)
    val targetY = random.nextFloatIn(preferredYRange)
    val startX = (targetX + random.nextFloatIn(-0.08f..0.08f)).coerceIn(0.08f, 0.92f)
    val launchDuration = random.nextFloatIn(0.55f..0.85f)
    val pattern = FireworkPattern.entries[random.nextInt(FireworkPattern.entries.size)]
    val palette = FireworkPalettes[random.nextInt(FireworkPalettes.size)]
    val burstDuration = when (pattern) {
        FireworkPattern.WILLOW -> random.nextFloatIn(1.65f..2.1f)
        FireworkPattern.RING -> random.nextFloatIn(1.25f..1.6f)
        else -> random.nextFloatIn(1.35f..1.75f)
    }
    val sparks = buildSparks(pattern, palette, random)
    return FireworkRocket(
        createdAtSec = createdAtSec,
        launchDurationSec = launchDuration,
        burstDurationSec = burstDuration,
        startX = startX,
        targetX = targetX,
        targetY = targetY,
        pattern = pattern,
        primaryColor = palette.first(),
        sparks = sparks,
    )
}

private fun buildSparks(
    pattern: FireworkPattern,
    palette: List<Color>,
    random: Random,
): List<FireworkSpark> = when (pattern) {
    FireworkPattern.CHRYSANTHEMUM -> {
        val count = 30
        List(count) { i ->
            val baseAngle = (i.toFloat() / count) * (2f * PI.toFloat())
            val jitter = random.nextFloatIn(-0.12f..0.12f)
            FireworkSpark(
                angleRad = baseAngle + jitter,
                speed = random.nextFloatIn(0.16f..0.34f),
                color = palette[i % palette.size],
                radiusDp = random.nextFloatIn(1.7f..2.7f),
                gravity = 0.14f,
                drag = 1.65f,
                twinklePhase = random.nextFloatIn(0f..6.28f),
            )
        }
    }
    FireworkPattern.RING -> {
        val outer = List(22) { i ->
            val angle = (i.toFloat() / 22f) * (2f * PI.toFloat())
            FireworkSpark(
                angleRad = angle,
                speed = 0.27f + random.nextFloatIn(-0.015f..0.015f),
                color = palette[0],
                radiusDp = 2.3f,
                gravity = 0.11f,
                drag = 1.55f,
                twinklePhase = random.nextFloatIn(0f..6.28f),
            )
        }
        val inner = List(10) { i ->
            val angle = (i.toFloat() / 10f) * (2f * PI.toFloat())
            FireworkSpark(
                angleRad = angle,
                speed = 0.13f,
                color = palette[2],
                radiusDp = 2.0f,
                gravity = 0.11f,
                drag = 1.55f,
                twinklePhase = random.nextFloatIn(0f..6.28f),
            )
        }
        outer + inner
    }
    FireworkPattern.WILLOW -> {
        val count = 24
        List(count) { i ->
            val angle = (i.toFloat() / count) * (2f * PI.toFloat()) + random.nextFloatIn(-0.08f..0.08f)
            FireworkSpark(
                angleRad = angle,
                speed = random.nextFloatIn(0.14f..0.28f),
                color = if (i % 3 == 0) Color(0xFFFFF3B0) else Color(0xFFFFD166),
                radiusDp = random.nextFloatIn(1.6f..2.3f),
                gravity = 0.24f,
                drag = 1.35f,
                twinklePhase = random.nextFloatIn(0f..6.28f),
            )
        }
    }
    FireworkPattern.STARBURST -> {
        val points = 6
        val count = 24
        List(count) { i ->
            val angle = (i.toFloat() / count) * (2f * PI.toFloat())
            val starFactor = 0.55f + 0.45f * ((cos(angle * points) + 1f) * 0.5f)
            FireworkSpark(
                angleRad = angle,
                speed = 0.32f * starFactor,
                color = palette[i % palette.size],
                radiusDp = if (starFactor > 0.85f) 2.6f else 1.8f,
                gravity = 0.12f,
                drag = 1.6f,
                twinklePhase = random.nextFloatIn(0f..6.28f),
            )
        }
    }
}

/** Normalized offset from burst center at [elapsedSec] after detonation, in min-dimension units. */
internal fun sparkDisplacement(spark: FireworkSpark, elapsedSec: Float): Offset {
    if (elapsedSec <= 0f) return Offset.Zero
    val dampedDistance = spark.speed * (1f - exp(-spark.drag * elapsedSec)) / spark.drag
    val dx = cos(spark.angleRad) * dampedDistance
    val dy = sin(spark.angleRad) * dampedDistance + 0.5f * spark.gravity * elapsedSec * elapsedSec
    return Offset(dx, dy)
}

internal fun launchPosition(
    startX: Float,
    targetX: Float,
    targetY: Float,
    progress: Float,
): Offset {
    val clamped = progress.coerceIn(0f, 1f)
    val eased = 1f - (1f - clamped).pow(3)
    val x = startX + (targetX - startX) * clamped
    val y = 1.02f + (targetY - 1.02f) * eased
    return Offset(x, y)
}

private fun Random.nextFloatIn(range: ClosedFloatingPointRange<Float>): Float =
    range.start + nextFloat() * (range.endInclusive - range.start)

/**
 * Full-screen New Year's Eve fireworks overlay drawn behind UI content.
 * Runs continuously while [active] is true, and launches an immediate salvo whenever [salvoNonce] increments.
 */
@Composable
internal fun FireworksBackdrop(
    active: Boolean,
    salvoNonce: Int,
    modifier: Modifier = Modifier,
) {
    val rockets = remember { mutableStateListOf<FireworkRocket>() }
    var frameClockNanos by remember { mutableLongStateOf(0L) }
    var elapsedMillis by remember { mutableLongStateOf(0L) }
    val currentActive by rememberUpdatedState(active)

    LaunchedEffect(salvoNonce) {
        if (salvoNonce <= 0) return@LaunchedEffect
        val nowSec = elapsedMillis / 1000f
        val zones = listOf(0.16f..0.36f, 0.40f..0.60f, 0.64f..0.84f)
        zones.forEachIndexed { index, xZone ->
            rockets.add(
                spawnFireworkRocket(
                    createdAtSec = nowSec + index * 0.18f,
                    preferredXRange = xZone,
                    preferredYRange = 0.14f..0.44f,
                ),
            )
        }
    }

    val running = active || rockets.isNotEmpty()

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect

        var startNanos = 0L
        var nextSpawnSec = elapsedMillis / 1000f + if (rockets.isEmpty()) 0.2f else 0.95f

        while (currentActive || rockets.isNotEmpty()) {
            withFrameNanos { frameNanos ->
                if (startNanos == 0L) {
                    startNanos = frameNanos - elapsedMillis * 1_000_000L
                }
                val currentSec = (frameNanos - startNanos) / 1_000_000_000f
                elapsedMillis = (currentSec * 1000f).toLong()
                frameClockNanos = frameNanos

                if (currentActive && currentSec >= nextSpawnSec && rockets.size < MAX_CONCURRENT_ROCKETS) {
                    rockets.add(spawnFireworkRocket(createdAtSec = currentSec))
                    nextSpawnSec = currentSec + Random.nextFloatIn(MIN_SPAWN_INTERVAL_SEC..MAX_SPAWN_INTERVAL_SEC)
                }

                var i = rockets.lastIndex
                while (i >= 0) {
                    val rocket = rockets[i]
                    if (currentSec - rocket.createdAtSec >= rocket.totalDurationSec) {
                        rockets.removeAt(i)
                    }
                    i--
                }
            }
        }
    }

    if (!running) return

    Canvas(modifier.fillMaxSize()) {
        // Read frameClockNanos inside DrawScope so Compose invalidates draw on every animation frame.
        @Suppress("UNUSED_VARIABLE")
        val tick = frameClockNanos
        val nowSec = elapsedMillis / 1000f
        val scale = size.minDimension

        rockets.forEach { rocket ->
            val age = nowSec - rocket.createdAtSec
            if (age < 0f) return@forEach

            if (age < rocket.launchDurationSec) {
                val p = age / rocket.launchDurationSec
                val headNorm = launchPosition(rocket.startX, rocket.targetX, rocket.targetY, p)
                val tailNorm = launchPosition(
                    rocket.startX,
                    rocket.targetX,
                    rocket.targetY,
                    (p - 0.12f).coerceAtLeast(0f),
                )
                val head = Offset(headNorm.x * size.width, headNorm.y * size.height)
                val tail = Offset(tailNorm.x * size.width, tailNorm.y * size.height)
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, rocket.primaryColor.copy(alpha = 0.85f)),
                        start = tail,
                        end = head,
                    ),
                    start = tail,
                    end = head,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.9f),
                    radius = 2.2.dp.toPx(),
                    center = head,
                )
            } else {
                val burstAge = age - rocket.launchDurationSec
                val burstProgress = (burstAge / rocket.burstDurationSec).coerceIn(0f, 1f)
                val center = Offset(rocket.targetX * size.width, rocket.targetY * size.height)

                // Initial flash halo at detonation.
                if (burstProgress < 0.28f) {
                    val flashT = burstProgress / 0.28f
                    val flashAlpha = (1f - flashT).pow(2) * 0.45f
                    val flashRadius = scale * (0.04f + 0.14f * flashT)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = flashAlpha),
                                rocket.primaryColor.copy(alpha = flashAlpha * 0.65f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = flashRadius,
                        ),
                        radius = flashRadius,
                        center = center,
                    )
                }

                val baseAlpha = (1f - burstProgress.pow(1.7f)).coerceIn(0f, 1f)
                val trailStep = 0.085f

                rocket.sparks.forEach { spark ->
                    val currentDisp = sparkDisplacement(spark, burstAge)
                    val prevDisp = sparkDisplacement(spark, (burstAge - trailStep).coerceAtLeast(0f))
                    val head = Offset(center.x + currentDisp.x * scale, center.y + currentDisp.y * scale)
                    val tail = Offset(center.x + prevDisp.x * scale, center.y + prevDisp.y * scale)

                    val twinkle = if (burstProgress > 0.55f) {
                        0.65f + 0.35f * sin(burstAge * 26f + spark.twinklePhase)
                    } else {
                        1f
                    }
                    val alpha = (baseAlpha * twinkle).coerceIn(0f, 1f)
                    if (alpha <= 0.01f) return@forEach

                    val radiusPx = spark.radiusDp.dp.toPx() * (1f - 0.35f * burstProgress)
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, spark.color.copy(alpha = alpha * 0.7f)),
                            start = tail,
                            end = head,
                        ),
                        start = tail,
                        end = head,
                        strokeWidth = (radiusPx * 1.15f).coerceAtLeast(1.dp.toPx()),
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = spark.color.copy(alpha = alpha),
                        radius = radiusPx,
                        center = head,
                    )
                    if (burstProgress < 0.45f) {
                        drawCircle(
                            color = Color.White.copy(alpha = alpha * 0.75f),
                            radius = radiusPx * 0.45f,
                            center = head,
                        )
                    }
                }
            }
        }
    }
}
