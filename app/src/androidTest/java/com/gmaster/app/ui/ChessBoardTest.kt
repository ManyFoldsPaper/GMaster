package com.gmaster.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.ui.components.ChessBoard
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ChessBoardTest {

    @get:Rule
    val rule = createComposeRule()

    private val startBoard = Board.empty()
    private val startSquares = (0..127).map { startBoard.pieceAt(it) }
    private val movable = startBoard.generateLegalMoves().map { it.from }.toSet()

    private fun setBoard(orientation: Side, taps: MutableList<Int>) {
        rule.setContent {
            Box(Modifier.size(320.dp).testTag("board")) {
                ChessBoard(
                    squares = startSquares,
                    orientation = orientation,
                    selected = Sq.NONE,
                    legalTargets = emptySet(),
                    movableSquares = movable,
                    lastMove = null,
                    checkSquare = Sq.NONE,
                    enabled = true,
                    onSquareTap = { taps.add(it) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    /** Centre of a square using the same outer-margin geometry as ChessBoard. */
    private fun squareCentre(file: Int, rank: Int, orientation: Side): Offset {
        val width = with(rule.density) { 320.dp.toPx() }
        val margin = width * 0.045f
        val cell = (width - margin * 2f) / 8f
        val column = if (orientation == Side.WHITE) file else 7 - file
        val row = if (orientation == Side.WHITE) 7 - rank else rank
        return Offset(
            x = margin + (column + 0.5f) * cell,
            y = margin + (row + 0.5f) * cell,
        )
    }

    @Test
    fun whiteOrientationMapsTapsToSquares() {
        val taps = mutableListOf<Int>()
        setBoard(Side.WHITE, taps)
        rule.onNodeWithTag("board").performTouchInput {
            click(squareCentre(4, 1, Side.WHITE)) // e2
            click(squareCentre(4, 3, Side.WHITE)) // e4
        }
        assertEquals(listOf(Sq.parse("e2"), Sq.parse("e4")), taps)
    }

    @Test
    fun blackOrientationFlipsCoordinates() {
        val taps = mutableListOf<Int>()
        setBoard(Side.BLACK, taps)
        rule.onNodeWithTag("board").performTouchInput {
            click(squareCentre(3, 6, Side.BLACK)) // d7 when flipped
        }
        assertEquals(listOf(Sq.parse("d7")), taps)
    }
}
