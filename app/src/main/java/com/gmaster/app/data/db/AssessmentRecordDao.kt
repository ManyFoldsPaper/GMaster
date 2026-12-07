package com.gmaster.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AssessmentRecordDao {

    @Insert
    suspend fun insert(record: AssessmentRecordEntity): Long

    @Query("SELECT * FROM assessment_record ORDER BY completedAt DESC")
    fun observeRecent(): Flow<List<AssessmentRecordEntity>>

    @Query("SELECT * FROM assessment_record ORDER BY completedAt DESC LIMIT 1")
    suspend fun latest(): AssessmentRecordEntity?

    @Query("SELECT COUNT(*) FROM assessment_record")
    suspend fun count(): Int

    @Query("DELETE FROM assessment_record")
    suspend fun clear()
}
