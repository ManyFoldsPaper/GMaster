package com.gmaster.app.domain

import com.gmaster.app.domain.model.CoachId
import com.gmaster.app.domain.model.Difficulty
import com.gmaster.app.domain.model.ThemeId
import com.gmaster.app.domain.model.TimeControl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainModelTest {

    @Test
    fun `all sixteen difficulty levels are present and ordered`() {
        assertEquals(16, Difficulty.entries.size)
        assertEquals(
            listOf(
                100, 200, 300, 400, 500, 600, 700, 800, 900, 1000,
                1300, 1500, 1700, 2000, 2400, 2700,
            ),
            Difficulty.entries.map { it.elo },
        )
    }

    @Test
    fun `time controls match the requested set`() {
        assertEquals(5, TimeControl.entries.size)
        assertEquals("1 min", TimeControl.ONE_MINUTE.label)
        assertEquals(60_000L, TimeControl.ONE_MINUTE.initialMillis)
        assertTrue(TimeControl.UNLIMITED.isUnlimited)
        assertFalse(TimeControl.TEN_MINUTES.isUnlimited)
    }

    @Test
    fun `five coaches are defined with unique accents`() {
        assertEquals(5, CoachId.entries.size)
        assertEquals(
            listOf("Tabeen", "Matthew", "ManyFolds", "Radit", "Ira"),
            CoachId.entries.map { it.displayName },
        )
        assertEquals(5, CoachId.entries.map { it.accentArgb }.toSet().size)
    }

    @Test
    fun `chess dot com is the default and every theme is implemented`() {
        assertEquals(ThemeId.CHESS_COM, ThemeId.entries.first())
        assertTrue(ThemeId.entries.all { it.implemented })
        assertEquals(4, ThemeId.entries.size)
    }
}
