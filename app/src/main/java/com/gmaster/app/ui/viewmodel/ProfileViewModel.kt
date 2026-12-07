package com.gmaster.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gmaster.app.data.db.AssessmentRecordDao
import com.gmaster.app.data.db.AssessmentRecordEntity
import com.gmaster.app.data.prefs.SettingsRepository
import com.gmaster.app.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Profile header plus the full history of strength assessments, newest first. */
data class ProfileUiState(
    val playerName: String = "Player",
    val estimateElo: Int = 0,
    val estimateLow: Int = 0,
    val estimateHigh: Int = 0,
    val history: List<AssessmentRecordEntity> = emptyList(),
    val loading: Boolean = true,
)

class ProfileViewModel(
    settingsRepository: SettingsRepository,
    assessmentDao: AssessmentRecordDao,
) : ViewModel() {

    val state: StateFlow<ProfileUiState> = combine(
        settingsRepository.settings,
        assessmentDao.observeRecent(),
    ) { settings, history ->
        ProfileUiState(
            playerName = settings.playerName,
            estimateElo = settings.assessmentElo,
            estimateLow = settings.assessmentLow,
            estimateHigh = settings.assessmentHigh,
            history = history,
            loading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(),
    )

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer {
                ProfileViewModel(
                    settingsRepository = container.settingsRepository,
                    assessmentDao = container.assessmentRecordDao,
                )
            }
        }
    }
}
