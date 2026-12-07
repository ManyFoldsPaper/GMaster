package com.gmaster.app.ui.viewmodel

import com.gmaster.app.data.db.GameRecordDao
import com.gmaster.app.data.db.GameRecordEntity
import com.gmaster.app.data.prefs.UserSettings
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.domain.model.TimeControl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeDao : GameRecordDao {
        val inserted = mutableListOf<GameRecordEntity>()

        override suspend fun insert(game: GameRecordEntity): Long {
            inserted.add(game)
            return inserted.size.toLong()
        }

        override fun observeRecent(): Flow<List<GameRecordEntity>> = flowOf(inserted.toList())

        override fun observeCount(): Flow<Int> = flowOf(inserted.size)

        override suspend fun count(): Int = inserted.size

        override suspend fun clear() {
            inserted.clear()
        }
    }

    private fun viewModel(dao: FakeDao = FakeDao()) = GameViewModel(
        settings = UserSettings(defaultTimeControl = TimeControl.UNLIMITED),
        gameRecordDao = dao,
        now = { 0L },
        tickerEnabled = false,
    )

    @Test
    fun tapToMoveSelectsThenPlays() {
        val viewModel = viewModel()
        viewModel.onSquareTap(Sq.parse("e2"))
        assertEquals(Sq.parse("e2"), viewModel.state.value.selected)
        assertTrue(viewModel.state.value.legalTargets.contains(Sq.parse("e4")))

        viewModel.onSquareTap(Sq.parse("e4"))
        val state = viewModel.state.value
        assertEquals(1, state.history.size)
        assertEquals("e4", state.history.first().san)
        assertEquals(Side.BLACK, state.sideToMove)
        assertEquals(Sq.NONE, state.selected)
    }

    @Test
    fun illegalTapClearsSelection() {
        val viewModel = viewModel()
        viewModel.onSquareTap(Sq.parse("e2"))
        viewModel.onSquareTap(Sq.parse("e5"))
        val state = viewModel.state.value
        assertTrue(state.history.isEmpty())
        assertEquals(Sq.NONE, state.selected)
    }

    @Test
    fun captureUpdatesMaterial() {
        val viewModel = viewModel()
        val sequence = listOf(
            "e2" to "e4", "d7" to "d5", "e4" to "d5",
        )
        for ((from, to) in sequence) {
            viewModel.onSquareTap(Sq.parse(from))
            viewModel.onSquareTap(Sq.parse(to))
        }
        val state = viewModel.state.value
        assertEquals(3, state.history.size)
        assertEquals(listOf(Pieces.PAWN), state.whiteCaptured)
    }

    @Test
    fun undoRestoresTurn() {
        val viewModel = viewModel()
        viewModel.onSquareTap(Sq.parse("e2"))
        viewModel.onSquareTap(Sq.parse("e4"))
        viewModel.undo()
        val state = viewModel.state.value
        assertTrue(state.history.isEmpty())
        assertEquals(Side.WHITE, state.sideToMove)
        assertEquals(Pieces.of(Pieces.PAWN, Side.WHITE), state.squares[Sq.parse("e2")])
    }

    @Test
    fun resignPersistsExactlyOneRecord() = runTest(dispatcher) {
        val dao = FakeDao()
        val viewModel = viewModel(dao)
        runCurrent()
        viewModel.resign()
        runCurrent()
        assertEquals(1, dao.inserted.size)
        assertEquals("0-1", dao.inserted.first().result)
        assertEquals("resignation", dao.inserted.first().termination)
        assertTrue(viewModel.state.value.isOver)
        assertTrue(viewModel.state.value.showResult)
    }

    @Test
    fun rematchClearsBoard() {
        val viewModel = viewModel()
        viewModel.onSquareTap(Sq.parse("e2"))
        viewModel.onSquareTap(Sq.parse("e4"))
        viewModel.rematch()
        val state = viewModel.state.value
        assertTrue(state.history.isEmpty())
        assertEquals(Side.WHITE, state.sideToMove)
        assertEquals(Pieces.of(Pieces.PAWN, Side.WHITE), state.squares[Sq.parse("e2")])
    }

    @Test
    fun flipChangesOrientationOnly() {
        val viewModel = viewModel()
        assertEquals(Side.WHITE, viewModel.state.value.orientation)
        viewModel.flipBoard()
        assertEquals(Side.BLACK, viewModel.state.value.orientation)
        assertEquals(Pieces.of(Pieces.PAWN, Side.WHITE), viewModel.state.value.squares[Sq.parse("e2")])
    }
}
