package com.gmaster.app.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** One shipped puzzle. [moves] is a space-separated UCI line starting with the solver. */
@Entity(tableName = "puzzle")
data class PuzzleEntity(
    @PrimaryKey val id: String,
    val fen: String,
    val moves: String,
    val rating: Int,
    val category: String,
    val themes: String,
    val san: String,
    val setupSan: String,
    val solver: String,
)

@Entity(
    tableName = "puzzle_attempt",
    indices = [
        Index(value = ["attemptedAt"]),
        Index(value = ["puzzleId"]),
    ],
)
data class PuzzleAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val puzzleId: String,
    val category: String,
    val puzzleRating: Int,
    val attemptedAt: Long,
    val solved: Boolean,
    val hintsUsed: Int,
    val elapsedMs: Long,
    /** User puzzle rating after this attempt. */
    val ratingAfter: Int,
)

/** Spaced-repetition state for one puzzle. */
@Entity(tableName = "puzzle_progress", indices = [Index(value = ["dueAt"])])
data class PuzzleProgressEntity(
    @PrimaryKey val puzzleId: String,
    val dueAt: Long,
    val intervalIndex: Int,
    val attempts: Int,
    val lapses: Int,
    val lastSolved: Boolean,
    val lastAttemptAt: Long,
)

@Dao
interface PuzzleDao {

    @Query("SELECT COUNT(*) FROM puzzle")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPuzzles(puzzles: List<PuzzleEntity>)

    @Query("SELECT * FROM puzzle")
    fun observePuzzles(): Flow<List<PuzzleEntity>>

    @Query("SELECT * FROM puzzle WHERE id = :id")
    suspend fun puzzle(id: String): PuzzleEntity?

    @Insert
    suspend fun insertAttempt(attempt: PuzzleAttemptEntity): Long

    @Query("SELECT * FROM puzzle_attempt ORDER BY attemptedAt DESC")
    fun observeAttempts(): Flow<List<PuzzleAttemptEntity>>

    @Query("SELECT COUNT(*) FROM puzzle_attempt WHERE solved = 1")
    fun observeSolvedCount(): Flow<Int>

    @Query("DELETE FROM puzzle_attempt")
    suspend fun clearAttempts()

    @Upsert
    suspend fun upsertProgress(progress: PuzzleProgressEntity)

    @Query("SELECT * FROM puzzle_progress")
    fun observeProgress(): Flow<List<PuzzleProgressEntity>>

    @Query("SELECT * FROM puzzle_progress WHERE puzzleId = :puzzleId")
    suspend fun progressFor(puzzleId: String): PuzzleProgressEntity?

    @Query("DELETE FROM puzzle_progress")
    suspend fun clearProgress()

    @Transaction
    suspend fun recordAttempt(attempt: PuzzleAttemptEntity, progress: PuzzleProgressEntity) {
        insertAttempt(attempt)
        upsertProgress(progress)
    }
}
