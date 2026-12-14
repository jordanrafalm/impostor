package com.impostor.app

import kotlin.random.Random

data class LocalMoment(val year: Int, val month: Int, val day: Int, val hour: Int, val isoDayOfWeek: Int) {
    val dateLabel: String get() = "${day.toString().padStart(2, '0')}.${month.toString().padStart(2, '0')}.$year"
}

expect fun currentLocalMoment(): LocalMoment

fun playersOnlineRange(moment: LocalMoment): IntRange = when (moment.isoDayOfWeek) {
    5 -> if (moment.hour < 16) 2..7 else 10..17
    6, 7 -> if (moment.hour < 15) 4..7 else 7..17
    else -> if (moment.hour < 16) 2..5 else 4..7
}

fun playersOnline(moment: LocalMoment, random: Random = Random): Int = playersOnlineRange(moment).random(random)

private val categoryPopularity = listOf(
    "adult", "animals", "flirt", "places", "international_stars", "professions",
)

fun <T> sortByPopularity(items: List<T>, id: (T) -> String): List<T> =
    items.sortedBy {
        when {
            id(it).startsWith("influencers-") -> 3
            else -> categoryPopularity.indexOf(id(it)).let { index ->
                when {
                    index < 0 -> Int.MAX_VALUE
                    index >= 3 -> index + 1
                    else -> index
                }
            }
        }
    }

internal fun <T> categorySections(items: List<T>, id: (T) -> String): Pair<List<T>, List<T>> {
    val christmas = items.filter { id(it) == "christmas" }
    val sex = items.filter { id(it) == "sex" }
    val otherCategories = items.filterNot { id(it) == "christmas" || id(it) == "sex" }
    val remaining = christmas + otherCategories.drop(3)
    val sexPosition = minOf(3, remaining.size)
    return otherCategories.take(3) to
        (remaining.take(sexPosition) + sex + remaining.drop(sexPosition))
}
