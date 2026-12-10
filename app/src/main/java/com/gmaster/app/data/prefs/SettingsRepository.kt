package com.gmaster.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.model.CoachId
import com.gmaster.app.domain.model.Difficulty
import com.gmaster.app.domain.model.ThemeId
import com.gmaster.app.domain.model.TimeControl
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "gmaster_settings",
)

/** Immutable snapshot of every user preference. Values are safe defaults until loaded. */
data class UserSettings(
    val theme: ThemeId = ThemeId.CHESS_COM,
    val tabletMode: Boolean = false,
    val defaultCoach: CoachId = CoachId.TABEEN,
    val defaultDifficulty: Difficulty = Difficulty.EIGHT_HUNDRED,
    val defaultTimeControl: TimeControl = TimeControl.TEN_MINUTES,
    /** True = play Stockfish; false = local two-player. */
    val engineOpponent: Boolean = true,
    /** Side the human plays in engine games. Local two-player ignores it. */
    val playerSide: Side = Side.WHITE,
    val voiceEnabled: Boolean = true,
    val voiceVolume: Float = 1f,
    val voiceRate: Float = 1f,
    /** Short UI and board sounds. */
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.8f,
    /** System haptics on board moves and important actions. */
    val hapticsEnabled: Boolean = true,
    val playerName: String = "Player",
    /** False until the mandatory first-launch assessment is completed. */
    val assessmentCompleted: Boolean = false,
    /** Latest estimate for quick display; 0 means no assessment yet. */
    val assessmentElo: Int = 0,
    val assessmentLow: Int = 0,
    val assessmentHigh: Int = 0,
    /** Local puzzle rating, updated after every attempt. */
    val puzzleRating: Int = 800,
)

/**
 * The single source of truth for preferences. Room owns records; DataStore owns settings.
 */
class SettingsRepository(context: Context) {

    private val dataStore = context.applicationContext.settingsDataStore

    val settings: Flow<UserSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences -> preferences.toUserSettings() }

    suspend fun setTheme(theme: ThemeId) {
        dataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setTabletMode(enabled: Boolean) {
        dataStore.edit { it[Keys.TABLET_MODE] = enabled }
    }

    suspend fun setDefaultCoach(coach: CoachId) {
        dataStore.edit { it[Keys.DEFAULT_COACH] = coach.name }
    }

    suspend fun setDefaultDifficulty(difficulty: Difficulty) {
        dataStore.edit { it[Keys.DEFAULT_DIFFICULTY] = difficulty.name }
    }

    suspend fun setDefaultTimeControl(timeControl: TimeControl) {
        dataStore.edit { it[Keys.DEFAULT_TIME_CONTROL] = timeControl.name }
    }

    suspend fun setEngineOpponent(enabled: Boolean) {
        dataStore.edit { it[Keys.ENGINE_OPPONENT] = enabled }
    }

    suspend fun setPlayerSide(side: Side) {
        dataStore.edit { it[Keys.PLAYER_SIDE] = side.name }
    }

    suspend fun setVoiceEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.VOICE_ENABLED] = enabled }
    }

    suspend fun setVoiceVolume(volume: Float) {
        dataStore.edit { it[Keys.VOICE_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setVoiceRate(rate: Float) {
        dataStore.edit { it[Keys.VOICE_RATE] = rate.coerceIn(0.5f, 2f) }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setSoundVolume(volume: Float) {
        dataStore.edit { it[Keys.SOUND_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setPuzzleRating(rating: Int) {
        dataStore.edit { it[Keys.PUZZLE_RATING] = rating.coerceIn(400, 2800) }
    }

    suspend fun setPlayerName(name: String) {
        val trimmed = name.trim().take(24).ifBlank { "Player" }
        dataStore.edit { it[Keys.PLAYER_NAME] = trimmed }
    }

    /**
     * Marks the assessment complete and stores its summary. Called only after the Room
     * record has been written, so process death can at worst repeat the assessment, never
     * skip it without a record.
     */
    suspend fun completeAssessment(elo: Int, low: Int, high: Int) {
        dataStore.edit {
            it[Keys.ASSESSMENT_COMPLETED] = true
            it[Keys.ASSESSMENT_ELO] = elo
            it[Keys.ASSESSMENT_LOW] = low
            it[Keys.ASSESSMENT_HIGH] = high
        }
    }

    /** Opens the mandatory assessment again for a reassessment. */
    suspend fun markAssessmentPending() {
        dataStore.edit { it[Keys.ASSESSMENT_COMPLETED] = false }
    }

    suspend fun resetToDefaults() {
        dataStore.edit { it.clear() }
    }

    private fun Preferences.toUserSettings(): UserSettings = UserSettings(
        theme = enumOrDefault(ThemeId.entries, this[Keys.THEME], ThemeId.CHESS_COM),
        tabletMode = this[Keys.TABLET_MODE] ?: false,
        defaultCoach = enumOrDefault(CoachId.entries, this[Keys.DEFAULT_COACH], CoachId.TABEEN),
        defaultDifficulty = enumOrDefault(
            Difficulty.entries,
            this[Keys.DEFAULT_DIFFICULTY],
            Difficulty.EIGHT_HUNDRED,
        ),
        defaultTimeControl = enumOrDefault(
            TimeControl.entries,
            this[Keys.DEFAULT_TIME_CONTROL],
            TimeControl.TEN_MINUTES,
        ),
        engineOpponent = this[Keys.ENGINE_OPPONENT] ?: true,
        playerSide = enumOrDefault(Side.entries, this[Keys.PLAYER_SIDE], Side.WHITE),
        voiceEnabled = this[Keys.VOICE_ENABLED] ?: true,
        voiceVolume = (this[Keys.VOICE_VOLUME] ?: 1f).coerceIn(0f, 1f),
        voiceRate = (this[Keys.VOICE_RATE] ?: 1f).coerceIn(0.5f, 2f),
        soundEnabled = this[Keys.SOUND_ENABLED] ?: true,
        soundVolume = (this[Keys.SOUND_VOLUME] ?: 0.8f).coerceIn(0f, 1f),
        hapticsEnabled = this[Keys.HAPTICS_ENABLED] ?: true,
        playerName = (this[Keys.PLAYER_NAME] ?: "Player").ifBlank { "Player" },
        assessmentCompleted = this[Keys.ASSESSMENT_COMPLETED] ?: false,
        assessmentElo = this[Keys.ASSESSMENT_ELO] ?: 0,
        assessmentLow = this[Keys.ASSESSMENT_LOW] ?: 0,
        assessmentHigh = this[Keys.ASSESSMENT_HIGH] ?: 0,
        puzzleRating = (this[Keys.PUZZLE_RATING] ?: 800).coerceIn(400, 2800),
    )

    private inline fun <reified T : Enum<T>> enumOrDefault(
        entries: List<T>,
        raw: String?,
        default: T,
    ): T = raw?.let { value -> entries.firstOrNull { it.name == value } } ?: default

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val TABLET_MODE = booleanPreferencesKey("tablet_mode")
        val DEFAULT_COACH = stringPreferencesKey("default_coach")
        val DEFAULT_DIFFICULTY = stringPreferencesKey("default_difficulty")
        val DEFAULT_TIME_CONTROL = stringPreferencesKey("default_time_control")
        val ENGINE_OPPONENT = booleanPreferencesKey("engine_opponent")
        val PLAYER_SIDE = stringPreferencesKey("player_side")
        val VOICE_ENABLED = booleanPreferencesKey("voice_enabled")
        val VOICE_VOLUME = floatPreferencesKey("voice_volume")
        val VOICE_RATE = floatPreferencesKey("voice_rate")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val PLAYER_NAME = stringPreferencesKey("player_name")
        val ASSESSMENT_COMPLETED = booleanPreferencesKey("assessment_completed")
        val ASSESSMENT_ELO = androidx.datastore.preferences.core.intPreferencesKey(
            "assessment_elo",
        )
        val ASSESSMENT_LOW = androidx.datastore.preferences.core.intPreferencesKey(
            "assessment_low",
        )
        val ASSESSMENT_HIGH = androidx.datastore.preferences.core.intPreferencesKey(
            "assessment_high",
        )
        val PUZZLE_RATING = intPreferencesKey("puzzle_rating")
    }
}
