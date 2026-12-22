package com.impostor.app

internal const val PARTY_REMINDER_HOUR = 22

internal data class PartyReminderDate(val year: Int, val month: Int, val day: Int)

/** Day of month (month is 1-based) of the first Friday in odd months or Saturday in even months. */
internal fun partyReminderDay(year: Int, month: Int): Int {
    val targetWeekday = if (month % 2 == 1) 5 else 6
    return 1 + (targetWeekday - dayOfWeek(year, month, 1) + 7) % 7
}

/**
 * Upcoming reminder dates, each at [PARTY_REMINDER_HOUR]:00, starting with the first one that
 * is still ahead of the given current moment.
 */
internal fun upcomingPartyReminders(
    year: Int,
    month: Int,
    day: Int,
    hour: Int,
    count: Int,
): List<PartyReminderDate> {
    val currentDay = partyReminderDay(year, month)
    val startsThisMonth = currentDay > day || (currentDay == day && hour < PARTY_REMINDER_HOUR)
    val startIndex = year * 12 + (month - 1) + if (startsThisMonth) 0 else 1
    return (0 until count).map { offset ->
        val index = startIndex + offset
        val reminderYear = index / 12
        val reminderMonth = index % 12 + 1
        PartyReminderDate(reminderYear, reminderMonth, partyReminderDay(reminderYear, reminderMonth))
    }
}

// Sakamoto's algorithm; 0 = Sunday.
private fun dayOfWeek(year: Int, month: Int, day: Int): Int {
    val offsets = intArrayOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)
    val adjustedYear = if (month < 3) year - 1 else year
    return (adjustedYear + adjustedYear / 4 - adjustedYear / 100 + adjustedYear / 400 + offsets[month - 1] + day) % 7
}

internal const val ONLINE_PROMO_HOUR = 18
internal const val ONLINE_PROMO_KEY = "onlineSoloLaunchV1"
internal const val ONLINE_PROMO_TITLE = "Chcesz zagrać solo w Impostora 18+?"
internal const val ONLINE_PROMO_BODY = "Wypróbuj nowy tryb ONLINE! #BezLogowania #SzybkaRozgrywka #DlaFanu"

internal fun LocalMoment.dateCode() = year * 10000 + month * 100 + day

/** A fixed pair of local calendar dates. Reopening the app never moves them. */
internal fun onlinePromoDates(anchor: Int, now: LocalMoment): List<PartyReminderDate> {
    if (anchor <= 0) return emptyList()
    val year = anchor / 10000
    val month = anchor / 100 % 100
    val day = anchor % 100
    val end = when (month) {
        2 -> if (year % 400 == 0 || (year % 4 == 0 && year % 100 != 0)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }
    val later = when {
        day + 2 <= end -> PartyReminderDate(year, month, day + 2)
        month == 12 -> PartyReminderDate(year + 1, 1, day + 2 - end)
        else -> PartyReminderDate(year, month + 1, day + 2 - end)
    }
    return listOf(PartyReminderDate(year, month, day), later).filter {
        val date = it.year * 10000 + it.month * 100 + it.day
        date > now.dateCode() || (date == now.dateCode() && now.hour < ONLINE_PROMO_HOUR)
    }
}

internal const val NYE_KEY = "impostor-nye-2026"
internal const val NYE_TITLE = "🎆 Sylwester 2026"
internal const val NYE_BODY = "Kto blefuje przed północą? Zagraj w nowego Impostora solo ONLINE lub ze znajomymi! 🎇"

internal data class SpecialReminder(val key: String, val date: PartyReminderDate, val hour: Int)

internal fun specialReminders(anchor: Int, now: LocalMoment): List<SpecialReminder> = buildList {
    for (date in onlinePromoDates(anchor, now)) {
        add(SpecialReminder("online-solo-${date.year*10000 + date.month*100 + date.day}", date, ONLINE_PROMO_HOUR))
    }
    if (now.dateCode() < 20261231 || (now.dateCode() == 20261231 && now.hour < 22)) {
        add(SpecialReminder(NYE_KEY, PartyReminderDate(2026, 12, 31), 22))
    }
}
