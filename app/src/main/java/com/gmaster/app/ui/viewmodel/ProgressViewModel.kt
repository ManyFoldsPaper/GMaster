package com.gmaster.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gmaster.app.data.db.GameRecordDao
import com.gmaster.app.data.db.PuzzleDao
import com.gmaster.app.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class ProgressViewModel(gameRecordDao: GameRecordDao, puzzleDao: PuzzleDao) : ViewModel() {

    val gameCount: StateFlow<Int> = gameRecordDao.observeCount().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
    )

    val puzzleSolved: StateFlow<Int> = puzzleDao.observeSolvedCount().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
    )

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer { ProgressViewModel(container.gameRecordDao, container.database.puzzleDao()) }
        }
    }
}
