package com.gmaster.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class ClockFormatTest {

    @Test
    fun formatsSecondsMinutesAndHours() {
        assertEquals("0.0", formatClock(0))
        assertEquals("0.0", formatClock(-50))
        assertEquals("9.8", formatClock(9_850))
        assertEquals("19.9", formatClock(19_950))
        assertEquals("0:20", formatClock(20_000))
        assertEquals("1:00", formatClock(60_000))
        assertEquals("10:00", formatClock(600_000))
        assertEquals("59:59", formatClock(3_599_000))
        assertEquals("1:00:00", formatClock(3_600_000))
    }
}
