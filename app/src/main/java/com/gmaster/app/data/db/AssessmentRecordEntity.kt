package com.gmaster.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One completed strength assessment. The stored breakdown makes the estimate auditable
 * later (puzzle count, short-game score) instead of keeping only a final number.
 */
@Entity(
    tableName = "assessment_record",
    indices = [Index(value = ["completedAt"])],
)
data class AssessmentRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val completedAt: Long,
    val estimateElo: Int,
    val lowElo: Int,
    val highElo: Int,
    val puzzleCorrect: Int,
    val puzzleTotal: Int,
    /** Short-game score in tenths (0..20), so draws are representable exactly. */
    val gameScoreTenths: Int,
    val durationMs: Long,
    /** INITIAL or REASSESS. */
    val mode: String,
)
