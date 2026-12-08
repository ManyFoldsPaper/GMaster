package com.gmaster.app.di

import android.content.Context
import com.gmaster.app.data.db.GMasterDatabase
import com.gmaster.app.data.engine.EngineRepository
import com.gmaster.app.data.db.GameRecordDao
import com.gmaster.app.data.prefs.SettingsRepository
import com.gmaster.app.data.puzzle.PuzzleRepository
import com.gmaster.app.data.voice.AndroidTtsVoice
import com.gmaster.app.domain.coach.CoachVoice

/**
 * Manual dependency container. Keeping wiring explicit avoids a DI framework's build
 * and startup cost, and makes the graph obvious while the app is small.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val database: GMasterDatabase = GMasterDatabase.getInstance(appContext)
    val gameRecordDao: GameRecordDao = database.gameRecordDao()
    val assessmentRecordDao: com.gmaster.app.data.db.AssessmentRecordDao =
        database.assessmentRecordDao()

    val puzzleRepository: PuzzleRepository by lazy {
        PuzzleRepository(appContext, database.puzzleDao())
    }

    /** One engine process for the whole app, shared by analysis and opponent play. */
    val engineRepository: EngineRepository by lazy { EngineRepository(appContext) }

    /** One TextToSpeech session; created lazily so startup stays cheap. */
    val coachVoice: CoachVoice by lazy { AndroidTtsVoice(appContext) }
}
