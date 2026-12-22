package com.impostor.app

import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdaptiveLayoutTest {
    @Test
    fun `mode swipe requires threshold and follows tab order in both layout directions`() {
        fun swipe(mode: HomeMode, drag: Float, rtl: Boolean = false, enabled: Boolean = true) =
            homeModeAfterSwipe(mode, drag, 48f, if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr, enabled)
        assertEquals(HomeMode.CLASSIC, swipe(HomeMode.CLASSIC, -47f))
        assertEquals(HomeMode.DUEL, swipe(HomeMode.CLASSIC, -48f))
        assertEquals(HomeMode.CLASSIC, swipe(HomeMode.DUEL, 48f))
        assertEquals(HomeMode.ONLINE, swipe(HomeMode.DUEL, -80f))
        assertEquals(HomeMode.DUEL, swipe(HomeMode.DUEL, -80f, enabled = false))
        assertEquals(HomeMode.DUEL, swipe(HomeMode.CLASSIC, 48f, rtl = true))
        assertEquals(HomeMode.DUEL, swipe(HomeMode.ONLINE, -48f, rtl = true))
    }

    @Test
    fun `mode transition enters from the selected tab side`() {
        assertEquals(1, homeModeSlideDirection(true, LayoutDirection.Ltr))
        assertEquals(-1, homeModeSlideDirection(false, LayoutDirection.Ltr))
        assertEquals(-1, homeModeSlideDirection(true, LayoutDirection.Rtl))
        assertEquals(1, homeModeSlideDirection(false, LayoutDirection.Rtl))
    }

    @Test
    fun `should choose category columns from available width`() {
        assertEquals(1, categoryColumnCount(311f))
        assertEquals(2, categoryColumnCount(312f))
        assertEquals(2, categoryColumnCount(473f))
        assertEquals(3, categoryColumnCount(474f))
    }

    @Test
    fun `should never show a secret after release interruption or identity reset`() {
        assertTrue(canShowRevealSecret(holding = true, active = true, identityVisible = false))
        assertFalse(canShowRevealSecret(holding = false, active = true, identityVisible = false))
        assertFalse(canShowRevealSecret(holding = true, active = false, identityVisible = false))
        assertFalse(canShowRevealSecret(holding = true, active = true, identityVisible = true))
    }
}
