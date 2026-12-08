package com.gmaster.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        GameRecordEntity::class,
        AssessmentRecordEntity::class,
        PuzzleEntity::class,
        PuzzleAttemptEntity::class,
        PuzzleProgressEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class GMasterDatabase : RoomDatabase() {

    abstract fun gameRecordDao(): GameRecordDao

    abstract fun assessmentRecordDao(): AssessmentRecordDao

    abstract fun puzzleDao(): PuzzleDao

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

        /** Adds the bundled puzzle catalogue, attempts and review scheduling. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `puzzle` (
                        `id` TEXT NOT NULL,
                        `fen` TEXT NOT NULL,
                        `moves` TEXT NOT NULL,
                        `rating` INTEGER NOT NULL,
                        `category` TEXT NOT NULL,
                        `themes` TEXT NOT NULL,
                        `san` TEXT NOT NULL,
                        `setupSan` TEXT NOT NULL,
                        `solver` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `puzzle_attempt` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `puzzleId` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `puzzleRating` INTEGER NOT NULL,
                        `attemptedAt` INTEGER NOT NULL,
                        `solved` INTEGER NOT NULL,
                        `hintsUsed` INTEGER NOT NULL,
                        `elapsedMs` INTEGER NOT NULL,
                        `ratingAfter` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_puzzle_attempt_attemptedAt` " +
                        "ON `puzzle_attempt` (`attemptedAt`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_puzzle_attempt_puzzleId` " +
                        "ON `puzzle_attempt` (`puzzleId`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `puzzle_progress` (
                        `puzzleId` TEXT NOT NULL,
                        `dueAt` INTEGER NOT NULL,
                        `intervalIndex` INTEGER NOT NULL,
                        `attempts` INTEGER NOT NULL,
                        `lapses` INTEGER NOT NULL,
                        `lastSolved` INTEGER NOT NULL,
                        `lastAttemptAt` INTEGER NOT NULL,
                        PRIMARY KEY(`puzzleId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_puzzle_progress_dueAt` " +
                        "ON `puzzle_progress` (`dueAt`)",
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
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
