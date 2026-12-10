package com.gmaster.app.di

import android.content.Context
import com.gmaster.app.data.audio.SoundEffects
import com.gmaster.app.data.db.GMasterDatabase
import com.gmaster.app.data.engine.EngineRepository
import com.gmaster.app.data.db.GameRecordDao
import com.gmaster.app.data.prefs.SettingsRepository
import com.gmaster.app.data.puzzle.PuzzleRepository
import com.gmaster.app.data.voice.NeuralCoachVoice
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

    /**
     * Five bundled neural coach voices. Loading the model happens on a background
     * dispatcher; the first screen is never blocked by it.
     */
    val coachVoice: CoachVoice by lazy { NeuralCoachVoice(appContext) }

    /** One SoundPool for UI, board and result cues. */
    val soundEffects: SoundEffects by lazy { SoundEffects(appContext) }
}
