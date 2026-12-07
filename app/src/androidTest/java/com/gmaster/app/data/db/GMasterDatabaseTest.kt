package com.gmaster.app.data.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GMasterDatabaseTest {

    private fun newDatabase(): GMasterDatabase {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return Room.inMemoryDatabaseBuilder(context, GMasterDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @Test
    fun insertAndCountGameRecords() = runBlocking {
        val database = newDatabase()
        try {
            val dao = database.gameRecordDao()
            assertEquals(0, dao.count())

            val id = dao.insert(
                GameRecordEntity(
                    playedAt = 1_700_000_000_000L,
                    mode = "vs_coach",
                    coachId = "TABEEN",
                    coachElo = 800,
                    playerColor = "WHITE",
                    result = "1-0",
                    termination = "CHECKMATE",
                    pgn = "1. e4 e5",
                    timeControl = "TEN_MINUTES",
                    durationMs = 42_000L,
                ),
            )

            assertEquals(1, dao.count())
            assertEquals(1L, id)
        } finally {
            database.close()
        }
    }

    @Test
    fun clearingHistoryRemovesRows() = runBlocking {
        val database = newDatabase()
        try {
            val dao = database.gameRecordDao()
            dao.insert(
                GameRecordEntity(
                    playedAt = 1L,
                    mode = "vs_coach",
                    coachId = "IRA",
                    coachElo = 2000,
                    playerColor = "BLACK",
                    result = "0-1",
                    termination = "RESIGNATION",
                    pgn = "",
                    timeControl = "UNLIMITED",
                    durationMs = 1L,
                ),
            )
            assertEquals(1, dao.count())
            dao.clear()
            assertEquals(0, dao.count())
        } finally {
            database.close()
        }
    }

    @Test
    fun assessmentHistoryIsStoredNewestFirst() = runBlocking {
        val database = newDatabase()
        try {
            val dao = database.assessmentRecordDao()
            assertEquals(0, dao.count())
            dao.insert(
                AssessmentRecordEntity(
                    completedAt = 1_700_000_000_000L,
                    estimateElo = 900,
                    lowElo = 750,
                    highElo = 1050,
                    puzzleCorrect = 4,
                    puzzleTotal = 8,
                    gameScoreTenths = 10,
                    durationMs = 120_000L,
                    mode = "INITIAL",
                ),
            )
            dao.insert(
                AssessmentRecordEntity(
                    completedAt = 1_700_000_100_000L,
                    estimateElo = 1100,
                    lowElo = 950,
                    highElo = 1250,
                    puzzleCorrect = 6,
                    puzzleTotal = 8,
                    gameScoreTenths = 15,
                    durationMs = 100_000L,
                    mode = "REASSESS",
                ),
            )
            assertEquals(2, dao.count())
            assertEquals(1100, dao.latest()?.estimateElo)
            assertEquals(2, dao.observeRecent().first().size)
            dao.clear()
            assertEquals(0, dao.count())
        } finally {
            database.close()
        }
    }
}
