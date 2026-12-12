package com.impostor.app

import androidx.compose.ui.unit.LayoutDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AdaptiveLayoutTest {
    @Test
    fun `mode swipe requires threshold and follows tab order in both layout directions`() {
        assertFalse(homeModeAfterSwipe(false, -47f, 48f, LayoutDirection.Ltr))
        assertTrue(homeModeAfterSwipe(false, -48f, 48f, LayoutDirection.Ltr))
        assertFalse(homeModeAfterSwipe(true, 48f, 48f, LayoutDirection.Ltr))
        assertTrue(homeModeAfterSwipe(true, -80f, 48f, LayoutDirection.Ltr))
        assertTrue(homeModeAfterSwipe(false, 48f, 48f, LayoutDirection.Rtl))
        assertFalse(homeModeAfterSwipe(true, -48f, 48f, LayoutDirection.Rtl))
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
