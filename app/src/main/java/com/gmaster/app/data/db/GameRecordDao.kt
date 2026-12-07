package com.gmaster.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GameRecordDao {

    @Insert
    suspend fun insert(game: GameRecordEntity): Long

    @Query("SELECT * FROM game_record ORDER BY playedAt DESC")
    fun observeRecent(): Flow<List<GameRecordEntity>>

    @Query("SELECT COUNT(*) FROM game_record")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM game_record")
    suspend fun count(): Int

    @Query("DELETE FROM game_record")
    suspend fun clear()
}
