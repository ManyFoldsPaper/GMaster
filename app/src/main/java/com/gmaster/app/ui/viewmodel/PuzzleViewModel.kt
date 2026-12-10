package com.gmaster.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.gmaster.app.data.prefs.SettingsRepository
import com.gmaster.app.data.prefs.UserSettings
import com.gmaster.app.data.puzzle.PuzzleRepository
import com.gmaster.app.di.AppContainer
import com.gmaster.app.domain.chess.Move
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.domain.model.CoachId
import com.gmaster.app.domain.puzzle.Puzzle
import com.gmaster.app.domain.puzzle.PuzzleAttemptSummary
import com.gmaster.app.domain.puzzle.PuzzleCategory
import com.gmaster.app.domain.puzzle.PuzzleCoach
import com.gmaster.app.domain.puzzle.PuzzleMoveResult
import com.gmaster.app.domain.puzzle.PuzzleProgressSummary
import com.gmaster.app.domain.puzzle.PuzzleRating
import com.gmaster.app.domain.puzzle.PuzzleRecommender
import com.gmaster.app.domain.puzzle.PuzzleSession
import com.gmaster.app.domain.puzzle.PuzzleStats
import com.gmaster.app.domain.puzzle.PuzzleStatsCalculator
import java.util.TimeZone
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategorySummary(
    val category: PuzzleCategory,
    val total: Int,
    val solved: Int,
    val due: Int,
)

data class PuzzleDashboardUi(
    val loading: Boolean = true,
    val puzzles: List<Puzzle> = emptyList(),
    val stats: PuzzleStats = PuzzleStats(),
    val categories: List<CategorySummary> = emptyList(),
    val selectedCategory: PuzzleCategory? = null,
    val recommendation: Puzzle? = null,
)

enum class PuzzlePlayStatus { PLAYING, SOLVED, REVEALED }

data class PendingPuzzlePromotion(val from: Int, val to: Int)

data class PuzzlePlayUi(
    val puzzle: Puzzle,
    val squares: List<Int>,
    val orientation: Side,
    val selected: Int,
    val legalTargets: Set<Int>,
    val movableSquares: Set<Int>,
    val lastMove: Move?,
    val checkSquare: Int,
    val enabled: Boolean,
    val awaitingReply: Boolean,
    val status: PuzzlePlayStatus,
    val feedback: String?,
    val feedbackIsError: Boolean,
    val hint: String?,
    val hintsUsed: Int,
    val coach: CoachId,
    val coachLine: String,
    val explanation: String?,
    val solutionLine: String,
    val ratingDelta: Int?,
    val showResult: Boolean,
    val pendingPromotion: PendingPuzzlePromotion?,
    val appliedSteps: Int = 0,
    val wrongAttempts: Int = 0,
)

/**
 * Drives the Puzzles tab and a single puzzle attempt. Dashboard data comes from Room;
 * the attempt itself is a pure [PuzzleSession] plus presentation/coaching state here.
 */
class PuzzleViewModel(
    private val repository: PuzzleRepository,
    private val settingsRepository: SettingsRepository,
    private val voice: com.gmaster.app.domain.coach.CoachVoice,
) : ViewModel() {

    private val selectedCategory = MutableStateFlow<PuzzleCategory?>(null)
    private val _play = MutableStateFlow<PuzzlePlayUi?>(null)
    val play: StateFlow<PuzzlePlayUi?> = _play.asStateFlow()

    private var latestPuzzles: List<Puzzle> = emptyList()
    private var latestProgress: Map<String, PuzzleProgressSummary> = emptyMap()
    private var latestRating: Int = PuzzleRating.DEFAULT
    private var latestSettings: UserSettings? = null

    val dashboard: StateFlow<PuzzleDashboardUi> = combine(
        repository.observePuzzles(),
        repository.observeAttempts(),
        repository.observeProgress(),
        settingsRepository.settings,
        selectedCategory,
    ) { puzzles, attempts, progress, settings, filter ->
        latestPuzzles = puzzles
        latestProgress = progress.associateBy { it.puzzleId }
        latestRating = settings.puzzleRating
        latestSettings = settings
        val now = System.currentTimeMillis()
        val progressMap = latestProgress
        val stats = PuzzleStatsCalculator.compute(
            rating = settings.puzzleRating,
            attempts = attempts,
            progress = progress,
            nowMillis = now,
            tzOffsetMillis = TimeZone.getDefault().getOffset(now),
        )
        val categories = PuzzleCategory.entries.map { category ->
            val inCategory = puzzles.filter { it.category == category }
            CategorySummary(
                category = category,
                total = inCategory.size,
                solved = inCategory.count { progressMap[it.id]?.lastSolved == true },
                due = inCategory.count { progressMap[it.id]?.dueAtMillis?.let { due -> due <= now } == true },
            )
        }
        PuzzleDashboardUi(
            loading = puzzles.isEmpty(),
            puzzles = puzzles,
            stats = stats,
            categories = categories,
            selectedCategory = filter,
            recommendation = PuzzleRecommender.next(
                puzzles = puzzles,
                progress = progressMap,
                userRating = settings.puzzleRating,
                nowMillis = now,
                category = filter,
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PuzzleDashboardUi(),
    )

    private var session: PuzzleSession? = null
    private var playStatus = PuzzlePlayStatus.PLAYING
    private var selectedSquare = Sq.NONE
    private var feedback: String? = null
    private var feedbackIsError = false
    private var currentHint: String? = null
    private var coachLine: String = ""
    private var explanation: String? = null
    private var ratingDelta: Int? = null
    private var showResult = false
    private var pendingPromotion: PendingPuzzlePromotion? = null
    private var startedAtMillis: Long = 0L
    private var replyJob: Job? = null
    private var recorded = false

    init {
        viewModelScope.launch { repository.ensureSeeded() }
    }

    fun selectCategory(category: PuzzleCategory?) {
        selectedCategory.value = category
    }

    fun startRecommended() {
        dashboard.value.recommendation?.let(::startPuzzle)
    }

    fun startPuzzle(puzzle: Puzzle) {
        replyJob?.cancel()
        replyJob = null
        session = PuzzleSession(puzzle)
        playStatus = PuzzlePlayStatus.PLAYING
        selectedSquare = Sq.NONE
        feedback = null
        feedbackIsError = false
        currentHint = null
        coachLine = PuzzleCoach.intro(entriesCoach(puzzle), puzzle)
        explanation = null
        ratingDelta = null
        showResult = false
        pendingPromotion = null
        startedAtMillis = System.currentTimeMillis()
        recorded = false
        emitPlay()
        speak(coachLine)
    }

    fun onSquareTap(square: Int) {
        val current = session ?: return
        val ui = _play.value ?: return
        if (ui.status != PuzzlePlayStatus.PLAYING || ui.awaitingReply || pendingPromotion != null) return
        val legal = current.legalMoves()

        if (selectedSquare == Sq.NONE) {
            if (legal.any { it.from == square }) selectedSquare = square
            emitPlay()
            return
        }
        if (square == selectedSquare) {
            selectedSquare = Sq.NONE
            emitPlay()
            return
        }
        val candidates = legal.filter { it.from == selectedSquare && it.to == square }
        if (candidates.isEmpty()) {
            selectedSquare = if (legal.any { it.from == square }) square else Sq.NONE
            emitPlay()
            return
        }
        if (candidates.any { it.promotion != 0 }) {
            pendingPromotion = PendingPuzzlePromotion(selectedSquare, square)
            emitPlay()
            return
        }
        perform(candidates.first())
    }

    fun choosePromotion(promotionType: Int) {
        val pending = pendingPromotion ?: return
        pendingPromotion = null
        val move = session?.legalMoves()?.firstOrNull {
            it.from == pending.from && it.to == pending.to && it.promotion == promotionType
        }
        if (move != null) perform(move) else emitPlay()
    }

    fun cancelPromotion() {
        pendingPromotion = null
        emitPlay()
    }

    fun hint() {
        val current = session ?: return
        if (playStatus != PuzzlePlayStatus.PLAYING) return
        val text = current.hint()
        currentHint = text
        feedback = null
        feedbackIsError = false
        val line = PuzzleCoach.hint(entriesCoach(current.puzzle), text)
        coachLine = line
        emitPlay()
        speak(line)
    }

    fun retry() {
        val puzzle = session?.puzzle ?: return
        startPuzzle(puzzle)
    }

    fun showSolution() {
        val current = session ?: return
        if (playStatus != PuzzlePlayStatus.PLAYING) return
        current.reveal()
        finishAttempt(solved = false)
    }

    fun dismissResult() {
        showResult = false
        emitPlay()
    }

    fun nextPuzzle() {
        val exclude = session?.puzzle?.id
        val filter = selectedCategory.value
        val pool = latestPuzzles.filter { it.id != exclude && (filter == null || it.category == filter) }
        val next = PuzzleRecommender.next(
            puzzles = pool,
            progress = latestProgress,
            userRating = latestRating,
            nowMillis = System.currentTimeMillis(),
            category = filter,
        ) ?: latestPuzzles.firstOrNull { it.id != exclude }
        if (next != null) startPuzzle(next) else exit()
    }

    fun exit() {
        replyJob?.cancel()
        replyJob = null
        session = null
        _play.value = null
    }

    override fun onCleared() {
        replyJob?.cancel()
        super.onCleared()
    }

    private fun perform(move: Move) {
        val current = session ?: return
        when (val result = current.playPlayerMove(move)) {
            is PuzzleMoveResult.Correct -> {
                selectedSquare = Sq.NONE
                feedback = null
                feedbackIsError = false
                currentHint = null
                coachLine = PuzzleCoach.correct(entriesCoach(current.puzzle), result.step)
                if (result.solved) {
                    finishAttempt(solved = true)
                } else {
                    emitPlay()
                    scheduleOpponentReply()
                }
            }
            is PuzzleMoveResult.Wrong -> {
                selectedSquare = Sq.NONE
                feedback = PuzzleCoach.wrong(entriesCoach(current.puzzle))
                feedbackIsError = true
                emitPlay()
                speak(feedback.orEmpty())
            }
            PuzzleMoveResult.Illegal -> {
                selectedSquare = Sq.NONE
                emitPlay()
            }
        }
    }

    private fun scheduleOpponentReply() {
        replyJob?.cancel()
        replyJob = viewModelScope.launch {
            delay(450)
            val current = session ?: return@launch
            current.applyOpponentReply()
            emitPlay()
        }
    }

    private fun finishAttempt(solved: Boolean) {
        val current = session ?: return
        if (recorded) return
        recorded = true
        val puzzle = current.puzzle
        val coach = entriesCoach(puzzle)
        val elapsed = (System.currentTimeMillis() - startedAtMillis).coerceAtLeast(0L)
        val newRating = PuzzleRating.updated(
            userRating = latestRating,
            puzzleRating = puzzle.rating,
            solved = solved,
            hintsUsed = current.hintLevel,
        )
        ratingDelta = newRating - latestRating
        latestRating = newRating
        playStatus = if (solved) PuzzlePlayStatus.SOLVED else PuzzlePlayStatus.REVEALED
        explanation = PuzzleCoach.explanation(puzzle)
        coachLine = if (solved) {
            PuzzleCoach.solved(coach, puzzle, current.hintLevel)
        } else {
            PuzzleCoach.revealed(coach, puzzle)
        }
        showResult = true
        emitPlay()
        speak(coachLine)
        viewModelScope.launch {
            repository.recordAttempt(
                puzzle = puzzle,
                solved = solved,
                hintsUsed = current.hintLevel,
                elapsedMs = elapsed,
                ratingAfter = newRating,
                nowMillis = System.currentTimeMillis(),
            )
            settingsRepository.setPuzzleRating(newRating)
        }
    }

    private fun entriesCoach(puzzle: Puzzle): CoachId =
        CoachId.entries[puzzle.coachIndex % CoachId.entries.size]

    private fun emitPlay() {
        val current = session ?: return
        val board = current.board
        val pending = pendingPromotion
        val status = playStatus
        val coach = entriesCoach(current.puzzle)
        val legalTargets = if (selectedSquare != Sq.NONE) {
            current.legalMovesFrom(selectedSquare).mapTo(HashSet()) { it.to }
        } else {
            emptySet()
        }
        _play.value = PuzzlePlayUi(
            puzzle = current.puzzle,
            squares = board.squares.toList(),
            orientation = current.solverSide,
            selected = selectedSquare,
            legalTargets = legalTargets,
            movableSquares = current.movableSquares(),
            lastMove = current.lastMove,
            checkSquare = if (board.isInCheck(board.side)) board.kingSquare(board.side) else Sq.NONE,
            enabled = status == PuzzlePlayStatus.PLAYING &&
                !current.awaitingReply &&
                pending == null,
            awaitingReply = current.awaitingReply,
            status = status,
            feedback = feedback,
            feedbackIsError = feedbackIsError,
            hint = currentHint,
            hintsUsed = current.hintLevel,
            coach = coach,
            coachLine = coachLine,
            explanation = explanation,
            solutionLine = current.solutionText(),
            ratingDelta = ratingDelta,
            showResult = showResult,
            pendingPromotion = pending,
            appliedSteps = current.appliedSteps.size,
            wrongAttempts = current.wrongAttempts,
        )
    }

    private fun speak(line: String) {
        val settings = latestSettings ?: return
        if (!settings.voiceEnabled || line.isBlank()) return
        val coach = session?.puzzle?.let(::entriesCoach) ?: settings.defaultCoach
        voice.speak(coach, line, settings.voiceRate, settings.voiceVolume)
    }

    companion object {
        fun factory(container: AppContainer) = viewModelFactory {
            initializer {
                PuzzleViewModel(
                    repository = container.puzzleRepository,
                    settingsRepository = container.settingsRepository,
                    voice = container.coachVoice,
                )
            }
        }
    }
}
