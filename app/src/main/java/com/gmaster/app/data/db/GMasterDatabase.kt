package com.gmaster.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [GameRecordEntity::class, AssessmentRecordEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class GMasterDatabase : RoomDatabase() {

    abstract fun gameRecordDao(): GameRecordDao

    abstract fun assessmentRecordDao(): AssessmentRecordDao

    companion object {
        private const val DATABASE_NAME = "gmaster.db"

        /** Adds the assessment history table without touching saved games. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `assessment_record` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `completedAt` INTEGER NOT NULL,
                        `estimateElo` INTEGER NOT NULL,
                        `lowElo` INTEGER NOT NULL,
                        `highElo` INTEGER NOT NULL,
                        `puzzleCorrect` INTEGER NOT NULL,
                        `puzzleTotal` INTEGER NOT NULL,
                        `gameScoreTenths` INTEGER NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `mode` TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_assessment_record_completedAt` " +
                        "ON `assessment_record` (`completedAt`)",
                )
            }
        }

        @Volatile
        private var instance: GMasterDatabase? = null

        fun getInstance(context: Context): GMasterDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context).also { instance = it }
            }

        private fun build(context: Context): GMasterDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                GMasterDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
