package com.gmaster.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gmaster.app.data.db.GameRecordDao
import com.gmaster.app.data.prefs.SettingsRepository
import com.gmaster.app.data.prefs.UserSettings
import com.gmaster.app.di.AppContainer
import com.gmaster.app.domain.model.CoachId
import com.gmaster.app.domain.model.Difficulty
import com.gmaster.app.domain.model.ThemeId
import com.gmaster.app.domain.model.TimeControl
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val gameRecordDao: GameRecordDao,
) : ViewModel() {

    /**
     * Null until DataStore has produced the saved snapshot. The UI waits for this so a
     * saved theme is applied before the first real frame instead of flashing the default.
     */
    val settings: StateFlow<UserSettings?> = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    fun setTheme(theme: ThemeId) = viewModelScope.launch {
        settingsRepository.setTheme(theme)
    }

    fun setTabletMode(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setTabletMode(enabled)
    }

    fun setDefaultCoach(coach: CoachId) = viewModelScope.launch {
        settingsRepository.setDefaultCoach(coach)
    }

    fun setDefaultDifficulty(difficulty: Difficulty) = viewModelScope.launch {
        settingsRepository.setDefaultDifficulty(difficulty)
    }

    fun setDefaultTimeControl(timeControl: TimeControl) = viewModelScope.launch {
        settingsRepository.setDefaultTimeControl(timeControl)
    }

    fun setEngineOpponent(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setEngineOpponent(enabled)
    }

    fun setVoiceEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setVoiceEnabled(enabled)
    }

    fun setVoiceVolume(volume: Float) = viewModelScope.launch {
        settingsRepository.setVoiceVolume(volume)
    }

    fun setVoiceRate(rate: Float) = viewModelScope.launch {
        settingsRepository.setVoiceRate(rate)
    }

    fun setPlayerSide(side: com.gmaster.app.domain.chess.Side) = viewModelScope.launch {
        settingsRepository.setPlayerSide(side)
    }

    fun setSoundEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setSoundEnabled(enabled)
    }

    fun setSoundVolume(volume: Float) = viewModelScope.launch {
        settingsRepository.setSoundVolume(volume)
    }

    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setHapticsEnabled(enabled)
    }

    fun setPlayerName(name: String) = viewModelScope.launch {
        settingsRepository.setPlayerName(name)
    }

    /** Flags the mandatory assessment as pending; the app gate then reopens it. */
    fun beginReassessment() = viewModelScope.launch {
        settingsRepository.markAssessmentPending()
    }

    fun resetSettings(onDone: () -> Unit = {}) = viewModelScope.launch {
        settingsRepository.resetToDefaults()
        onDone()
    }

    fun clearGameHistory(onDone: () -> Unit = {}) = viewModelScope.launch {
        gameRecordDao.clear()
        onDone()
    }

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer {
                SettingsViewModel(container.settingsRepository, container.gameRecordDao)
            }
        }
    }
}
