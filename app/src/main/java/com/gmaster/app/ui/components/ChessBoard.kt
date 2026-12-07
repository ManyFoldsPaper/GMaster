package com.gmaster.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.gmaster.app.domain.chess.Move
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.ui.theme.GMasterColors
import com.gmaster.app.ui.theme.LocalGMasterColors

/** Solid Unicode glyphs shared by the board, capture strips and promotion dialog. */
object PieceGlyphs {
    fun of(type: Int): String = when (type) {
        Pieces.PAWN -> "\u265F"
        Pieces.KNIGHT -> "\u265E"
        Pieces.BISHOP -> "\u265D"
        Pieces.ROOK -> "\u265C"
        Pieces.QUEEN -> "\u265B"
        Pieces.KING -> "\u265A"
        else -> ""
    }

    fun fillColor(side: Side): Color =
        if (side == Side.WHITE) Color(0xFFFFFFFF) else Color(0xFF1B1A17)

    fun outlineColor(side: Side): Color =
        if (side == Side.WHITE) Color(0xFF23211D) else Color(0xFFFFFFFF)
}

/**
 * A single chess piece rendered with a solid fill and a contrast halo.
 *
 * The halo is produced by stamping the glyph around the centre in the outline
 * colour. Relying on `TextStyle.drawStyle = Stroke` proved unreliable across
 * font fallbacks (it rendered as a hollow outline), so we build the rim
 * ourselves and then paint an opaque glyph on top.
 */
@Composable
fun PieceGlyph(
    type: Int,
    side: Side,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val glyph = PieceGlyphs.of(type)
    if (glyph.isEmpty()) return
    val fill = PieceGlyphs.fillColor(side)
    val outline = PieceGlyphs.outlineColor(side)
    val base = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = fontSize,
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        // A slightly larger copy of the glyph acts as the outline. Two text
        // draws are far cheaper than stamping a halo around the shape.
        Text(
            text = glyph,
            style = base.copy(
                color = outline,
                fontSize = (fontSize.value * 1.16f).sp,
            ),
        )
        Text(text = glyph, style = base.copy(color = fill))
    }
}

/**
 * Interactive 0x88 chessboard supporting tap-to-move and drag-and-drop.
 * Board state is passed in as an immutable list of 128 squares; the composable
 * never mutates the game. The last move animates for 170 ms.
 */
@Composable
fun ChessBoard(
    squares: List<Int>,
    orientation: Side,
    selected: Int,
    legalTargets: Set<Int>,
    movableSquares: Set<Int>,
    lastMove: Move?,
    checkSquare: Int,
    enabled: Boolean,
    onSquareTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val coordinateStyle = MaterialTheme.typography.labelSmall.copy(
        fontFamily = FontFamily.SansSerif,
        fontSize = 10.sp,
    )
    val boardColors = LocalGMasterColors.current
    var dragFrom by remember { mutableStateOf(Sq.NONE) }
    var dragPoint by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }

    // Where a dragged piece was released. A drop must not replay as a slide from its
    // original square: the piece is already under the finger.
    var droppedFrom by remember { mutableStateOf(Sq.NONE) }
    var droppedTo by remember { mutableStateOf(Sq.NONE) }

    // Keying the Animatable on the move makes a fresh one start at 0 before the first
    // frame is drawn. Snapping to 0 inside a LaunchedEffect instead draws one frame
    // with the piece already on its destination and then jumps it back: that flash is
    // what made moves look glitchy.
    var previousMove by remember { mutableStateOf(lastMove) }
    val moveAnimation = remember(lastMove) {
        Animatable(if (lastMove == null || lastMove == previousMove) 1f else 0f)
    }

    LaunchedEffect(lastMove) {
        val move = lastMove
        val isNewMove = move != null && move != previousMove
        previousMove = move
        if (!isNewMove) {
            moveAnimation.snapTo(1f)
            return@LaunchedEffect
        }
        val wasDropped = move.from == droppedFrom && move.to == droppedTo
        droppedFrom = Sq.NONE
        droppedTo = Sq.NONE
        if (wasDropped) {
            moveAnimation.snapTo(1f)
            return@LaunchedEffect
        }
        moveAnimation.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 200, easing = MoveEasing),
        )
    }

    val tapInteraction = if (enabled) {
        Modifier.pointerInput(orientation) {
            detectTapGestures { offset ->
                val square = squareAtOffset(offset, size.width.toFloat(), orientation)
                if (square != Sq.NONE) onSquareTap(square)
            }
        }
    } else {
        Modifier
    }

    val dragInteraction = if (enabled) {
        Modifier.pointerInput(orientation, movableSquares) {
            detectDragGestures(
                onDragStart = { offset ->
                    val square = squareAtOffset(offset, size.width.toFloat(), orientation)
                    if (square != Sq.NONE && square in movableSquares) {
                        dragFrom = square
                        dragPoint = offset
                        dragging = true
                        onSquareTap(square)
                    }
                },
                onDrag = { change, amount ->
                    if (dragging) {
                        change.consume()
                        dragPoint += amount
                    }
                },
                onDragEnd = {
                    if (dragging) {
                        val from = dragFrom
                        val target = squareAtOffset(
                            dragPoint,
                            size.width.toFloat(),
                            orientation,
                        )
                        dragging = false
                        dragFrom = Sq.NONE
                        if (from != Sq.NONE && target != Sq.NONE && target != from) {
                            droppedFrom = from
                            droppedTo = target
                        }
                        onSquareTap(target)
                    }
                },
                onDragCancel = {
                    dragging = false
                    dragFrom = Sq.NONE
                },
            )
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .drawWithCache {
                val geometry = boardGeometry(size.minDimension)
                val width = size.width.toInt().coerceAtLeast(1)
                val height = size.height.toInt().coerceAtLeast(1)
                // Castling moves two pieces. Keep the rook out of the static layer too
                // so it slides with the king instead of teleporting.
                val castleRook = lastMove
                    ?.takeIf { it.castle }
                    ?.let { move ->
                        val from = if (move.to > move.from) move.from + 3 else move.from - 4
                        val to = if (move.to > move.from) move.from + 1 else move.from - 1
                        from to to
                    }
                val staticLayer = ImageBitmap(width, height)
                CanvasDrawScope().draw(
                    density = this,
                    layoutDirection = layoutDirection,
                    canvas = GraphicsCanvas(staticLayer),
                    size = size,
                ) {
                    drawStaticBoard(
                        squares = squares,
                        orientation = orientation,
                        selected = selected,
                        legalTargets = legalTargets,
                        lastMove = lastMove,
                        checkSquare = checkSquare,
                        dragging = dragging,
                        dragFrom = dragFrom,
                        castleRookTo = castleRook?.second ?: Sq.NONE,
                        geometry = geometry,
                        measurer = measurer,
                        coordinateStyle = coordinateStyle,
                        boardColors = boardColors,
                    )
                }
                onDrawBehind {
                    drawImage(staticLayer)
                    val progress = moveAnimation.value
                    lastMove?.let { move ->
                        val piece = squares.getOrElse(move.to) { Pieces.EMPTY }
                        val side = Pieces.side(piece)
                        if (piece != Pieces.EMPTY && side != null) {
                            val start = squareCenter(
                                geometry.origin, geometry.cell, move.from, orientation,
                            )
                            val end = squareCenter(
                                geometry.origin, geometry.cell, move.to, orientation,
                            )
                            drawPiece(
                                measurer = measurer,
                                glyph = PieceGlyphs.of(Pieces.type(piece)),
                                side = side,
                                center = lerp(start, end, progress),
                                cell = geometry.cell,
                            )
                        }
                    }
                    castleRook?.let { (rookFrom, rookTo) ->
                        val piece = squares.getOrElse(rookTo) { Pieces.EMPTY }
                        val side = Pieces.side(piece)
                        if (piece != Pieces.EMPTY && side != null) {
                            drawPiece(
                                measurer = measurer,
                                glyph = PieceGlyphs.of(Pieces.type(piece)),
                                side = side,
                                center = lerp(
                                    squareCenter(geometry.origin, geometry.cell, rookFrom, orientation),
                                    squareCenter(geometry.origin, geometry.cell, rookTo, orientation),
                                    progress,
                                ),
                                cell = geometry.cell,
                            )
                        }
                    }
                    if (dragging && dragFrom != Sq.NONE) {
                        val piece = squares.getOrElse(dragFrom) { Pieces.EMPTY }
                        val side = Pieces.side(piece)
                        if (piece != Pieces.EMPTY && side != null) {
                            drawPiece(
                                measurer = measurer,
                                glyph = PieceGlyphs.of(Pieces.type(piece)),
                                side = side,
                                center = dragPoint,
                                cell = geometry.cell * 1.12f,
                            )
                        }
                    }
                }
            }
            .then(tapInteraction)
            .then(dragInteraction),
    ) {}
}

/** Ease with a gentle start and a long settle, matching how a piece is set down. */
private val MoveEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/** Draws the squares, highlights, coordinates and every piece that is not moving. */
private fun DrawScope.drawStaticBoard(
    squares: List<Int>,
    orientation: Side,
    selected: Int,
    legalTargets: Set<Int>,
    lastMove: Move?,
    checkSquare: Int,
    dragging: Boolean,
    dragFrom: Int,
    castleRookTo: Int,
    geometry: BoardGeometry,
    measurer: TextMeasurer,
    coordinateStyle: TextStyle,
    boardColors: GMasterColors,
) {
    val boardSize = geometry.boardSize
    val cell = geometry.cell
    val origin = geometry.origin

    for (file in 0..7) {
        for (rank in 0..7) {
            val column = if (orientation == Side.WHITE) file else 7 - file
            val row = if (orientation == Side.WHITE) 7 - rank else rank
            val topLeft = Offset(origin.x + column * cell, origin.y + row * cell)
            val light = (file + rank) % 2 != 0
            drawRect(
                color = if (light) boardColors.boardLight else boardColors.boardDark,
                topLeft = topLeft,
                size = Size(cell, cell),
            )
        }
    }

    lastMove?.let { move ->
        drawSquareOverlay(origin, cell, move.from, orientation, boardColors.boardLastMove)
        drawSquareOverlay(origin, cell, move.to, orientation, boardColors.boardLastMove)
    }

    if (selected != Sq.NONE) {
        drawSquareOverlay(origin, cell, selected, orientation, boardColors.boardSelected)
    }

    if (checkSquare != Sq.NONE) {
        drawSquareOverlay(origin, cell, checkSquare, orientation, boardColors.boardCheck)
    }

    for (target in legalTargets) {
        val center = squareCenter(origin, cell, target, orientation)
        if (squares.getOrElse(target) { Pieces.EMPTY } == Pieces.EMPTY) {
            drawCircle(color = boardColors.boardLegal, radius = cell * 0.14f, center = center)
        } else {
            drawCircle(
                color = boardColors.boardLegal,
                radius = cell * 0.42f,
                center = center,
                style = Stroke(width = cell * 0.07f),
            )
        }
    }

    // Coordinates live in the outer margin so pieces never hide them. They use the
    // theme's muted text color, which contrasts with the board background.
    for (file in 0..7) {
        val column = if (orientation == Side.WHITE) file else 7 - file
        val layout = measurer.measure(('a' + file).toString(), coordinateStyle)
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(
                x = origin.x + column * cell + (cell - layout.size.width) / 2f,
                y = origin.y + boardSize + (geometry.margin - layout.size.height) / 2f,
            ),
            color = boardColors.mutedText,
        )
    }
    for (rank in 0..7) {
        val row = if (orientation == Side.WHITE) 7 - rank else rank
        val layout = measurer.measure((rank + 1).toString(), coordinateStyle)
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(
                x = (geometry.margin - layout.size.width) / 2f,
                y = origin.y + row * cell + (cell - layout.size.height) / 2f,
            ),
            color = boardColors.mutedText,
        )
    }

    for (file in 0..7) {
        for (rank in 0..7) {
            val square = Sq.of(file, rank)
            val piece = squares.getOrElse(square) { Pieces.EMPTY }
            if (piece == Pieces.EMPTY) continue
            if (dragging && square == dragFrom) continue
            if (lastMove?.to == square) continue
            if (square == castleRookTo) continue
            val side = Pieces.side(piece) ?: continue
            drawPiece(
                measurer = measurer,
                glyph = PieceGlyphs.of(Pieces.type(piece)),
                side = side,
                center = squareCenter(origin, cell, square, orientation),
                cell = cell,
            )
        }
    }

}

private data class BoardGeometry(
    val margin: Float,
    val origin: Offset,
    val cell: Float,
    val boardSize: Float,
)

private fun boardGeometry(width: Float): BoardGeometry {
    val margin = width * 0.045f
    val boardSize = width - margin * 2f
    return BoardGeometry(
        margin = margin,
        origin = Offset(margin, margin),
        cell = boardSize / 8f,
        boardSize = boardSize,
    )
}

private fun squareAtOffset(offset: Offset, boardWidth: Float, orientation: Side): Int {
    if (boardWidth <= 0f) return Sq.NONE
    val geometry = boardGeometry(boardWidth)
    val x = offset.x - geometry.origin.x
    val y = offset.y - geometry.origin.y
    if (x < 0f || y < 0f || x >= geometry.boardSize || y >= geometry.boardSize) return Sq.NONE
    val column = (x / geometry.cell).toInt().coerceIn(0, 7)
    val row = (y / geometry.cell).toInt().coerceIn(0, 7)
    val file = if (orientation == Side.WHITE) column else 7 - column
    val rank = if (orientation == Side.WHITE) 7 - row else row
    return Sq.of(file, rank)
}

private fun DrawScope.drawSquareOverlay(
    origin: Offset,
    cell: Float,
    square: Int,
    orientation: Side,
    color: Color,
) {
    val file = Sq.file(square)
    val rank = Sq.rank(square)
    val column = if (orientation == Side.WHITE) file else 7 - file
    val row = if (orientation == Side.WHITE) 7 - rank else rank
    drawRect(
        color = color,
        topLeft = Offset(origin.x + column * cell, origin.y + row * cell),
        size = Size(cell, cell),
    )
}

private fun squareCenter(origin: Offset, cell: Float, square: Int, orientation: Side): Offset {
    val file = Sq.file(square)
    val rank = Sq.rank(square)
    val column = if (orientation == Side.WHITE) file else 7 - file
    val row = if (orientation == Side.WHITE) 7 - rank else rank
    return Offset(
        x = origin.x + (column + 0.5f) * cell,
        y = origin.y + (row + 0.5f) * cell,
    )
}

private fun DrawScope.drawPiece(
    measurer: TextMeasurer,
    glyph: String,
    side: Side,
    center: Offset,
    cell: Float,
) {
    if (glyph.isEmpty()) return
    val base = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = (cell * 0.8f).sp,
    )
    val probe = measurer.measure(glyph, style = base)
    val longest = maxOf(probe.size.width, probe.size.height).toFloat().coerceAtLeast(1f)
    val fitted = base.copy(
        fontSize = (cell * 0.8f * ((cell * 0.92f) / longest)).sp,
    )
    val measured = measurer.measure(glyph, style = fitted)
    val topLeft = Offset(
        x = center.x - measured.size.width / 2f,
        y = center.y - measured.size.height / 2f,
    )
    // Draw a slightly larger glyph in the outline colour, then the normal
    // glyph on top. This gives a thin, even rim with only two text draws per
    // piece, which is much cheaper than stamping an eight-way halo.
    val outlineLayout = measurer.measure(
        text = glyph,
        style = fitted.copy(
            color = PieceGlyphs.outlineColor(side),
            fontSize = (fitted.fontSize.value * 1.16f).sp,
        ),
    )
    val fillLayout = measurer.measure(
        text = glyph,
        style = fitted.copy(color = PieceGlyphs.fillColor(side)),
    )
    drawText(
        textLayoutResult = outlineLayout,
        topLeft = Offset(
            x = center.x - outlineLayout.size.width / 2f,
            y = center.y - outlineLayout.size.height / 2f,
        ),
    )
    drawText(textLayoutResult = fillLayout, topLeft = topLeft)
}
