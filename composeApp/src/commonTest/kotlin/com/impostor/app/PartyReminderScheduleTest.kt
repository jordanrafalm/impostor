package com.impostor.app

import kotlin.test.Test
import kotlin.test.assertEquals

class PartyReminderScheduleTest {
    @Test fun newYearInvitationOnlyOnceBeforeMidnight() {
        val today = LocalMoment(2026,12,31,17,4)
        val eve = SpecialReminder(NYE_KEY, PartyReminderDate(2026,12,31), 22)
        assertEquals(listOf(18,22), specialReminders(20261229,today).map { it.hour })
        assertEquals(listOf(eve), specialReminders(0,today.copy(hour=21)))
        assertEquals(emptyList(), specialReminders(0,today.copy(hour=22)))
        assertEquals(emptyList(), specialReminders(0,today.copy(year=2027)))
        assertEquals(false, eve.date in upcomingPartyReminders(2026,12,1,0,2))
    }

    @Test fun onlinePromoNeverSlidesOrRepeats() {
        val day = LocalMoment(2026,12,31,17,4)
        val later = PartyReminderDate(2027,1,2)
        assertEquals(listOf(PartyReminderDate(2026,12,31),later), onlinePromoDates(20261231,day))
        assertEquals(listOf(later), onlinePromoDates(20261231,day.copy(hour=18)))
        assertEquals(emptyList(), onlinePromoDates(20261231,LocalMoment(2027,1,2,18,6)))
        assertEquals(emptyList(), onlinePromoDates(0,day))
        assertEquals(listOf(PartyReminderDate(2028,2,29)), onlinePromoDates(20280227,LocalMoment(2028,2,28,12,1)))
    }

    @Test
    fun `should pick first Friday in odd months and first Saturday in even months`() {
        // Given / When / Then
        assertEquals(2, partyReminderDay(2026, 1)) // Fri 2 Jan 2026
        assertEquals(7, partyReminderDay(2026, 2)) // Sat 7 Feb 2026
        assertEquals(6, partyReminderDay(2026, 11)) // Fri 6 Nov 2026
        assertEquals(5, partyReminderDay(2026, 12)) // Sat 5 Dec 2026
    }

    @Test
    fun `should start with this month when reminder is still ahead`() {
        // When
        val dates = upcomingPartyReminders(2026, 11, 6, 21, count = 1)

        // Then
        assertEquals(listOf(PartyReminderDate(2026, 11, 6)), dates)
    }

    @Test
    fun `should roll over to next year when reminder already passed in December`() {
        // When
        val dates = upcomingPartyReminders(2026, 12, 5, 22, count = 2)

        // Then
        assertEquals(
            listOf(PartyReminderDate(2027, 1, 1), PartyReminderDate(2027, 2, 6)),
            dates,
        )
    }
}
