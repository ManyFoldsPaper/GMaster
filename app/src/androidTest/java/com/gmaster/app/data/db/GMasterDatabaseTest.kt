package com.gmaster.app.data.db

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GMasterDatabaseTest {

    @get:Rule
    val migrationHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        GMasterDatabase::class.java,
    )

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
    fun migratesVersion2To3WithoutLosingGames() = runBlocking {
        val name = "migration-2-3.db"
        migrationHelper.createDatabase(name, 2).apply {
            execSQL(
                "INSERT INTO game_record " +
                    "(playedAt, mode, coachId, coachElo, playerColor, result, termination, pgn, " +
                    "timeControl, durationMs, analysisState) " +
                    "VALUES (1, 'vs_coach', 'TABEEN', 800, 'WHITE', '1-0', 'CHECKMATE', '', " +
                    "'TEN_MINUTES', 1, 'NONE')",
            )
            close()
        }
        val database = migrationHelper.runMigrationsAndValidate(
            name,
            3,
            true,
            GMasterDatabase.MIGRATION_2_3,
        )
        database.query("SELECT COUNT(*) FROM game_record").use { cursor ->
            cursor.moveToFirst()
            assertEquals(1, cursor.getInt(0))
        }
        database.query(
            "SELECT name FROM sqlite_master WHERE type='table' AND name IN " +
                "('puzzle', 'puzzle_attempt', 'puzzle_progress')",
        ).use { cursor ->
            assertEquals(3, cursor.count)
        }
        database.close()
    }

    @Test
    fun puzzleCatalogueAttemptsAndProgressAreStored() = runBlocking {
        val database = newDatabase()
        try {
            val dao = database.puzzleDao()
            assertEquals(0, dao.count())
            dao.insertPuzzles(
                listOf(
                    PuzzleEntity(
                        id = "p1",
                        fen = "6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1",
                        moves = "e1e8",
                        rating = 900,
                        category = "mateIn1",
                        themes = "mate mateIn1",
                        san = "Re8#",
                        setupSan = "Kg8",
                        solver = "w",
                    ),
                ),
            )
            assertEquals(1, dao.count())
            dao.recordAttempt(
                attempt = PuzzleAttemptEntity(
                    puzzleId = "p1",
                    category = "mateIn1",
                    puzzleRating = 900,
                    attemptedAt = 1_700_000_000_000L,
                    solved = true,
                    hintsUsed = 0,
                    elapsedMs = 4_000L,
                    ratingAfter = 832,
                ),
                progress = PuzzleProgressEntity(
                    puzzleId = "p1",
                    dueAt = 1_700_086_400_000L,
                    intervalIndex = 1,
                    attempts = 1,
                    lapses = 0,
                    lastSolved = true,
                    lastAttemptAt = 1_700_000_000_000L,
                ),
            )
            assertEquals(1, dao.observeAttempts().first().size)
            assertEquals(1, dao.observeProgress().first().size)
            assertEquals(1, dao.observePuzzles().first().size)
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
