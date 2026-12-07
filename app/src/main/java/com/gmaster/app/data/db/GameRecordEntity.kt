package com.gmaster.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One completed or abandoned game. The chess fields are populated from Phase 2 onward;
 * the table exists now so history has a stable schema from the start.
 */
@Entity(
    tableName = "game_record",
    indices = [Index(value = ["playedAt"])],
)
data class GameRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playedAt: Long,
    val mode: String,
    val coachId: String,
    val coachElo: Int,
    val playerColor: String,
    val result: String,
    val termination: String,
    val pgn: String,
    val timeControl: String,
    val durationMs: Long,
    val analysisState: String = AnalysisState.NOT_ANALYZED.name,
)

enum class AnalysisState {
    NOT_ANALYZED,
    QUEUED,
    RUNNING,
    COMPLETE,
    FAILED,
}
