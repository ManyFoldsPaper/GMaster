package com.gmaster.app.domain.coach

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpeningBookTest {

    @Test
    fun mainlinesAreNotDeviations() {
        assertFalse(OpeningBook.isDeviation(listOf("e2e4")))
        assertFalse(OpeningBook.isDeviation(listOf("e2e4", "e7e5", "g1f3", "b8c6")))
        assertFalse(OpeningBook.isDeviation(listOf("d2d4", "g8f6", "c2c4", "e7e6")))
    }

    @Test
    fun leavingABookLineIsADeviation() {
        assertTrue(OpeningBook.isDeviation(listOf("e2e4", "e7e5", "g1f3", "a7a6")))
        assertTrue(OpeningBook.isDeviation(listOf("e2e4", "e7e5", "b1c3", "b8c6")))
    }

    @Test
    fun unusualFirstMovesAreDeviations() {
        assertTrue(OpeningBook.isDeviation(listOf("a2a3")))
        assertTrue(OpeningBook.isDeviation(listOf("h2h3")))
    }

    @Test
    fun bookStopsMakingClaimsAfterFourPlies() {
        assertFalse(OpeningBook.isDeviation(listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4")))
        assertFalse(OpeningBook.isDeviation(listOf("a2a3", "a7a6", "b2b3", "b7b6", "c2c3")))
    }
}
