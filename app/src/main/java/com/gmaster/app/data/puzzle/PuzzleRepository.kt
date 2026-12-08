package com.gmaster.app.data.puzzle

import android.content.Context
import android.util.Log
import com.gmaster.app.data.db.PuzzleAttemptEntity
import com.gmaster.app.data.db.PuzzleDao
import com.gmaster.app.data.db.PuzzleEntity
import com.gmaster.app.data.db.PuzzleProgressEntity
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.puzzle.Puzzle
import com.gmaster.app.domain.puzzle.PuzzleAttemptSummary
import com.gmaster.app.domain.puzzle.PuzzleCategory
import com.gmaster.app.domain.puzzle.PuzzleProgressSummary
import com.gmaster.app.domain.puzzle.PuzzleSeed
import com.gmaster.app.domain.puzzle.SpacedRepetition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Owns the bundled puzzle catalogue and the student's attempts/review queue.
 *
 * The catalogue is seeded into Room once from the gzipped CC0 asset. Attempts and
 * progress are tiny, separate tables so clearing history never touches the catalogue.
 */
class PuzzleRepository(
    private val context: Context,
    private val dao: PuzzleDao,
) {
    private val seedMutex = Mutex()

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        seedMutex.withLock {
            if (dao.count() > 0) return@withLock
            val result = context.assets.open(PuzzleSeed.ASSET_PATH).use { PuzzleSeed.load(it) }
            if (result.skipped > 0) {
                Log.w(TAG, "Skipped ${result.skipped} malformed puzzle seed rows")
            }
            if (result.puzzles.isEmpty()) {
                Log.e(TAG, "Puzzle seed asset is empty or unreadable")
                return@withLock
            }
            dao.insertPuzzles(result.puzzles.map { it.toEntity() })
            Log.i(TAG, "Seeded ${result.puzzles.size} puzzles")
        }
    }

    fun observePuzzles(): Flow<List<Puzzle>> =
        dao.observePuzzles().map { rows -> rows.map { it.toDomain() } }

    fun observeAttempts(): Flow<List<PuzzleAttemptSummary>> =
        dao.observeAttempts().map { rows -> rows.map { it.toDomain() } }

    fun observeProgress(): Flow<List<PuzzleProgressSummary>> =
        dao.observeProgress().map { rows -> rows.map { it.toDomain() } }

    suspend fun recordAttempt(
        puzzle: Puzzle,
        solved: Boolean,
        hintsUsed: Int,
        elapsedMs: Long,
        ratingAfter: Int,
        nowMillis: Long,
    ) = withContext(Dispatchers.IO) {
        val existing = dao.progressFor(puzzle.id)
        val interval = SpacedRepetition.nextIntervalIndex(existing?.intervalIndex ?: -1, solved)
        dao.recordAttempt(
            attempt = PuzzleAttemptEntity(
                puzzleId = puzzle.id,
                category = puzzle.category.key,
                puzzleRating = puzzle.rating,
                attemptedAt = nowMillis,
                solved = solved,
                hintsUsed = hintsUsed,
                elapsedMs = elapsedMs,
                ratingAfter = ratingAfter,
            ),
            progress = PuzzleProgressEntity(
                puzzleId = puzzle.id,
                dueAt = SpacedRepetition.dueAt(nowMillis, interval, solved),
                intervalIndex = interval,
                attempts = (existing?.attempts ?: 0) + 1,
                lapses = (existing?.lapses ?: 0) + if (solved) 0 else 1,
                lastSolved = solved,
                lastAttemptAt = nowMillis,
            ),
        )
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        dao.clearAttempts()
        dao.clearProgress()
    }

    private fun PuzzleEntity.toDomain(): Puzzle = Puzzle(
        id = id,
        fen = fen,
        moves = moves.split(' ').filter { it.isNotBlank() },
        rating = rating,
        category = PuzzleCategory.fromKey(category) ?: PuzzleCategory.FORK,
        themes = themes.split(' ').filter { it.isNotBlank() },
        san = san.split(' ').filter { it.isNotBlank() },
        setupSan = setupSan,
        solverSide = if (solver == "b") Side.BLACK else Side.WHITE,
    )

    private fun Puzzle.toEntity(): PuzzleEntity = PuzzleEntity(
        id = id,
        fen = fen,
        moves = moves.joinToString(" "),
        rating = rating,
        category = category.key,
        themes = themes.joinToString(" "),
        san = san.joinToString(" "),
        setupSan = setupSan,
        solver = if (solverSide == Side.BLACK) "b" else "w",
    )

    private fun PuzzleAttemptEntity.toDomain(): PuzzleAttemptSummary = PuzzleAttemptSummary(
        puzzleId = puzzleId,
        category = PuzzleCategory.fromKey(category) ?: PuzzleCategory.FORK,
        puzzleRating = puzzleRating,
        attemptedAtMillis = attemptedAt,
        solved = solved,
        hintsUsed = hintsUsed,
    )

    private fun PuzzleProgressEntity.toDomain(): PuzzleProgressSummary = PuzzleProgressSummary(
        puzzleId = puzzleId,
        dueAtMillis = dueAt,
        intervalIndex = intervalIndex,
        attempts = attempts,
        lapses = lapses,
        lastSolved = lastSolved,
        lastAttemptAtMillis = lastAttemptAt,
    )

    private companion object {
        const val TAG = "PuzzleRepository"
    }
}
