package com.gmaster.app.domain.chess

/** Side to move / piece colour. */
enum class Side {
    WHITE,
    BLACK;

    fun opposite(): Side = if (this == WHITE) BLACK else WHITE

    val displayName: String get() = if (this == WHITE) "White" else "Black"
}

/**
 * Piece encoding used by the 0x88 board.
 *
 * The low three bits are the piece type; bit 3 marks White, bit 4 marks Black.
 * Keeping the encoding compact makes make/unmake and attack tests cheap.
 */
object Pieces {
    const val EMPTY = 0
    const val PAWN = 1
    const val KNIGHT = 2
    const val BISHOP = 3
    const val ROOK = 4
    const val QUEEN = 5
    const val KING = 6

    const val WHITE_BIT = 8
    const val BLACK_BIT = 16

    fun of(type: Int, side: Side): Int = type or sideBit(side)

    fun sideBit(side: Side): Int = if (side == Side.WHITE) WHITE_BIT else BLACK_BIT

    fun type(piece: Int): Int = piece and 7

    fun side(piece: Int): Side? = when {
        piece and WHITE_BIT != 0 -> Side.WHITE
        piece and BLACK_BIT != 0 -> Side.BLACK
        else -> null
    }

    fun isType(piece: Int, type: Int): Boolean = (piece and 7) == type

    fun letter(piece: Int): Char = when (piece and 7) {
        PAWN -> 'p'
        KNIGHT -> 'n'
        BISHOP -> 'b'
        ROOK -> 'r'
        QUEEN -> 'q'
        KING -> 'k'
        else -> ' '
    }

    fun fromLetter(letter: Char, side: Side): Int = of(
        when (letter.lowercaseChar()) {
            'p' -> PAWN
            'n' -> KNIGHT
            'b' -> BISHOP
            'r' -> ROOK
            'q' -> QUEEN
            'k' -> KING
            else -> EMPTY
        },
        side,
    )
}

/** 0x88 square helpers. Square 0 is a1; 119 is h8. */
object Sq {
    const val NONE = -1
    const val COUNT = 128

    fun of(file: Int, rank: Int): Int = rank * 16 + file

    fun file(square: Int): Int = square and 7

    fun rank(square: Int): Int = square ushr 4

    fun isValid(square: Int): Boolean = square in 0..127 && (square and 0x88) == 0

    fun name(square: Int): String = buildString(2) {
        append('a' + file(square))
        append('1' + rank(square))
    }

    fun parse(text: String): Int {
        if (text.length < 2) return NONE
        val file = text[0].lowercaseChar() - 'a'
        val rank = text[1] - '1'
        if (file !in 0..7 || rank !in 0..7) return NONE
        return of(file, rank)
    }

    fun sameColour(square: Int): Boolean =
        (file(square) + rank(square)) % 2 == 0
}

/**
 * A chess move. For promotions, [promotion] is a [Pieces] type (QUEEN, ROOK,
 * BISHOP or KNIGHT) and zero otherwise. The flags make unmake fast and exact.
 */
data class Move(
    val from: Int,
    val to: Int,
    val promotion: Int = 0,
    val enPassant: Boolean = false,
    val castle: Boolean = false,
    val doublePush: Boolean = false,
) {
    fun uci(): String = buildString {
        append(Sq.name(from))
        append(Sq.name(to))
        if (promotion != 0) append(Pieces.letter(promotion))
    }

    /** True when this move lands on the last rank and needs a promotion choice. */
    val isPromotion: Boolean get() = promotion != 0
}

/** How the current game ended, if it has ended. */
sealed interface GameStatus {
    val isGameOver: Boolean get() = this !is Ongoing && this !is Check

    data object Ongoing : GameStatus
    data object Check : GameStatus

    data class Checkmate(val winner: Side) : GameStatus
    data object Stalemate : GameStatus
    data object DrawFiftyMove : GameStatus
    data object DrawRepetition : GameStatus
    data object DrawInsufficientMaterial : GameStatus
    data class Resigned(val winner: Side) : GameStatus
    data class Timeout(val winner: Side) : GameStatus

    fun description(sideToMove: Side): String = when (this) {
        Ongoing -> "${sideToMove.displayName} to move"
        Check -> "${sideToMove.displayName} is in check"
        is Checkmate -> "Checkmate — ${winner.displayName} wins"
        Stalemate -> "Draw — stalemate"
        DrawFiftyMove -> "Draw — fifty-move rule"
        DrawRepetition -> "Draw — threefold repetition"
        DrawInsufficientMaterial -> "Draw — insufficient material"
        is Resigned -> "${winner.displayName} wins by resignation"
        is Timeout -> "${winner.displayName} wins on time"
    }

    fun resultString(sideToMove: Side): String = when (this) {
        is Checkmate -> if (winner == Side.WHITE) "1-0" else "0-1"
        is Resigned -> if (winner == Side.WHITE) "1-0" else "0-1"
        is Timeout -> if (winner == Side.WHITE) "1-0" else "0-1"
        Stalemate, DrawFiftyMove, DrawRepetition, DrawInsufficientMaterial -> "1/2-1/2"
        Ongoing, Check -> "*"
    }
}
