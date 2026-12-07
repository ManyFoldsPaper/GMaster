package com.gmaster.app.domain.chess

/**
 * Mutable 0x88 chess position with legal move generation and make/unmake.
 *
 * 0x88 makes off-board detection a single bit test and keeps the board small.
 * The engine is deliberately dependency-free so it can be tested exhaustively
 * on the JVM and reused by puzzles, lessons and the analysis pipeline.
 */
class Board private constructor(
    val squares: IntArray,
    var side: Side,
    var castling: Int,
    var epSquare: Int,
    var halfmoveClock: Int,
    var fullmoveNumber: Int,
) {
    var whiteKing: Int = -1
        private set
    var blackKing: Int = -1
        private set

    init {
        findKings()
    }

    fun kingSquare(side: Side): Int = if (side == Side.WHITE) whiteKing else blackKing

    fun pieceAt(square: Int): Int = squares[square]

    fun sideAt(square: Int): Side? = Pieces.side(squares[square])

    fun isEmpty(square: Int): Boolean = squares[square] == Pieces.EMPTY

    /** Castling-rights bits. */
    object Castling {
        const val WHITE_KING = 1
        const val WHITE_QUEEN = 2
        const val BLACK_KING = 4
        const val BLACK_QUEEN = 8
        const val ALL = 15
    }

    class Undo internal constructor(
        val captured: Int,
        val capturedSquare: Int,
        val castling: Int,
        val epSquare: Int,
        val halfmoveClock: Int,
        val fullmoveNumber: Int,
        val rookFrom: Int,
        val rookTo: Int,
    )

    fun makeMove(move: Move): Undo {
        val movingSide = side
        val movingPiece = squares[move.from]
        require(movingPiece != Pieces.EMPTY) { "No piece on ${Sq.name(move.from)}" }

        var capturedSquare = move.to
        var captured = squares[move.to]
        if (move.enPassant) {
            capturedSquare = if (movingSide == Side.WHITE) move.to - 16 else move.to + 16
            captured = squares[capturedSquare]
            squares[capturedSquare] = Pieces.EMPTY
        }

        val undo = Undo(
            captured = captured,
            capturedSquare = capturedSquare,
            castling = castling,
            epSquare = epSquare,
            halfmoveClock = halfmoveClock,
            fullmoveNumber = fullmoveNumber,
            rookFrom = if (move.castle) if (move.to > move.from) move.from + 3 else move.from - 4 else -1,
            rookTo = if (move.castle) if (move.to > move.from) move.from + 1 else move.from - 1 else -1,
        )

        squares[move.from] = Pieces.EMPTY
        squares[move.to] = if (move.promotion != 0) {
            Pieces.of(move.promotion, movingSide)
        } else {
            movingPiece
        }

        if (move.castle) {
            val rook = squares[undo.rookFrom]
            squares[undo.rookFrom] = Pieces.EMPTY
            squares[undo.rookTo] = rook
        }

        if (Pieces.type(movingPiece) == Pieces.KING) {
            if (movingSide == Side.WHITE) {
                whiteKing = move.to
                castling = castling and (Castling.WHITE_KING or Castling.WHITE_QUEEN).inv()
            } else {
                blackKing = move.to
                castling = castling and (Castling.BLACK_KING or Castling.BLACK_QUEEN).inv()
            }
        }

        // Moving or capturing a rook clears the matching right.
        if (move.from == Sq.of(0, 0) || move.to == Sq.of(0, 0)) {
            castling = castling and Castling.WHITE_QUEEN.inv()
        }
        if (move.from == Sq.of(7, 0) || move.to == Sq.of(7, 0)) {
            castling = castling and Castling.WHITE_KING.inv()
        }
        if (move.from == Sq.of(0, 7) || move.to == Sq.of(0, 7)) {
            castling = castling and Castling.BLACK_QUEEN.inv()
        }
        if (move.from == Sq.of(7, 7) || move.to == Sq.of(7, 7)) {
            castling = castling and Castling.BLACK_KING.inv()
        }

        epSquare = if (move.doublePush) (move.from + move.to) / 2 else Sq.NONE
        halfmoveClock = if (Pieces.type(movingPiece) == Pieces.PAWN || captured != Pieces.EMPTY) {
            0
        } else {
            halfmoveClock + 1
        }
        if (movingSide == Side.BLACK) fullmoveNumber++
        side = side.opposite()
        return undo
    }

    fun unmakeMove(move: Move, undo: Undo) {
        side = side.opposite()
        val movingSide = side
        castling = undo.castling
        epSquare = undo.epSquare
        halfmoveClock = undo.halfmoveClock
        fullmoveNumber = undo.fullmoveNumber

        val movedPiece = if (move.promotion != 0) {
            Pieces.of(Pieces.PAWN, movingSide)
        } else {
            squares[move.to]
        }

        squares[move.from] = movedPiece
        squares[move.to] = Pieces.EMPTY
        if (undo.capturedSquare == move.to) {
            squares[move.to] = undo.captured
        } else {
            squares[undo.capturedSquare] = undo.captured
        }

        if (move.castle) {
            val rook = squares[undo.rookTo]
            squares[undo.rookTo] = Pieces.EMPTY
            squares[undo.rookFrom] = rook
        }

        if (Pieces.type(movedPiece) == Pieces.KING) {
            if (movingSide == Side.WHITE) whiteKing = move.from else blackKing = move.from
        }
    }

    private fun findKings() {
        for (square in 0..127) {
            if (square and 0x88 != 0) continue
            val piece = squares[square]
            if (Pieces.type(piece) == Pieces.KING) {
                when (Pieces.side(piece)) {
                    Side.WHITE -> whiteKing = square
                    Side.BLACK -> blackKing = square
                    null -> Unit
                }
            }
        }
    }

    fun isInCheck(side: Side): Boolean =
        isSquareAttacked(kingSquare(side), side.opposite())

    fun isSquareAttacked(target: Int, by: Side): Boolean {        // Pawn attackers.
        val pawnDirection = if (by == Side.WHITE) 1 else -1
        for (fileDelta in intArrayOf(-1, 1)) {
            val attackerFile = Sq.file(target) - fileDelta
            val attackerRank = Sq.rank(target) - pawnDirection
            if (attackerFile in 0..7 && attackerRank in 0..7) {
                val attacker = Sq.of(attackerFile, attackerRank)
                val piece = squares[attacker]
                if (Pieces.type(piece) == Pieces.PAWN && Pieces.side(piece) == by) return true
            }
        }

        // Knight attackers.
        for (delta in KNIGHT_DELTAS) {
            val attacker = target + delta
            if (!Sq.isValid(attacker)) continue
            val piece = squares[attacker]
            if (Pieces.type(piece) == Pieces.KNIGHT && Pieces.side(piece) == by) return true
        }

        // King attackers.
        for (delta in KING_DELTAS) {
            val attacker = target + delta
            if (!Sq.isValid(attacker)) continue
            val piece = squares[attacker]
            if (Pieces.type(piece) == Pieces.KING && Pieces.side(piece) == by) return true
        }

        // Rook/queen attackers.
        for (delta in ROOK_DELTAS) {
            var square = target + delta
            while (Sq.isValid(square)) {
                val piece = squares[square]
                if (piece != Pieces.EMPTY) {
                    if (Pieces.side(piece) == by) {
                        val type = Pieces.type(piece)
                        if (type == Pieces.ROOK || type == Pieces.QUEEN) return true
                    }
                    break
                }
                square += delta
            }
        }

        // Bishop/queen attackers.
        for (delta in BISHOP_DELTAS) {
            var square = target + delta
            while (Sq.isValid(square)) {
                val piece = squares[square]
                if (piece != Pieces.EMPTY) {
                    if (Pieces.side(piece) == by) {
                        val type = Pieces.type(piece)
                        if (type == Pieces.BISHOP || type == Pieces.QUEEN) return true
                    }
                    break
                }
                square += delta
            }
        }

        return false
    }

    /**
     * True when the single piece on [from] attacks [target] geometrically. The target may
     * be empty or hold either colour. [isSquareAttacked] answers "does this side attack
     * the square"; this answers "does this piece attack it", which lets the coach name a
     * concrete threat without guessing which piece is responsible.
     */
    fun pieceAttacks(from: Int, target: Int): Boolean {
        if (!Sq.isValid(from) || !Sq.isValid(target) || from == target) return false
        val piece = squares[from]
        if (piece == Pieces.EMPTY) return false
        val type = Pieces.type(piece)
        val side = Pieces.side(piece) ?: return false
        val df = Sq.file(target) - Sq.file(from)
        val dr = Sq.rank(target) - Sq.rank(from)
        val adf = if (df < 0) -df else df
        val adr = if (dr < 0) -dr else dr

        return when (type) {
            Pieces.PAWN -> adf == 1 && dr == if (side == Side.WHITE) 1 else -1
            Pieces.KNIGHT -> (adf == 1 && adr == 2) || (adf == 2 && adr == 1)
            Pieces.KING -> adf <= 1 && adr <= 1
            Pieces.BISHOP -> adf == adr && adf > 0 && isPathClear(from, df, dr, target)
            Pieces.ROOK -> (df == 0) != (dr == 0) && isPathClear(from, df, dr, target)
            Pieces.QUEEN ->
                ((adf == adr && adf > 0) || (df == 0) != (dr == 0)) &&
                    isPathClear(from, df, dr, target)
            else -> false
        }
    }

    /** Walks from [from] towards [target] and reports whether every step is empty. */
    private fun isPathClear(from: Int, df: Int, dr: Int, target: Int): Boolean {
        val stepFile = df.compareTo(0)
        val stepRank = dr.compareTo(0)
        var file = Sq.file(from) + stepFile
        var rank = Sq.rank(from) + stepRank
        while (Sq.of(file, rank) != target) {
            if (squares[Sq.of(file, rank)] != Pieces.EMPTY) return false
            file += stepFile
            rank += stepRank
        }
        return true
    }

    /**
     * Enemy pieces pinned by [by]: a sliding piece of [by] sees one enemy piece and then a
     * more valuable enemy piece (or the king) along the same line. This is an exact
     * geometric test, so commentary can say "the bishop pins the knight" safely.
     */
    fun pinnedSquares(by: Side): Set<Int> {
        val pinned = HashSet<Int>()
        for (square in 0..127) {
            if (!Sq.isValid(square)) continue
            val piece = squares[square]
            if (Pieces.side(piece) != by) continue
            val deltas = when (Pieces.type(piece)) {
                Pieces.BISHOP -> BISHOP_DELTAS
                Pieces.ROOK -> ROOK_DELTAS
                Pieces.QUEEN -> BISHOP_DELTAS + ROOK_DELTAS
                else -> continue
            }
            for (delta in deltas) {
                var cursor = square + delta
                var front = Sq.NONE
                while (Sq.isValid(cursor)) {
                    val occupant = squares[cursor]
                    if (occupant != Pieces.EMPTY) {
                        if (Pieces.side(occupant) == by) break
                        if (front == Sq.NONE) {
                            front = cursor
                        } else {
                            val frontType = Pieces.type(squares[front])
                            val behindType = Pieces.type(occupant)
                            if (behindType == Pieces.KING || worth(behindType) > worth(frontType)) {
                                pinned.add(front)
                            }
                            break
                        }
                    }
                    cursor += delta
                }
            }
        }
        return pinned
    }

    private fun worth(type: Int): Int = when (type) {
        Pieces.PAWN -> 1
        Pieces.KNIGHT, Pieces.BISHOP -> 3
        Pieces.ROOK -> 5
        Pieces.QUEEN -> 9
        Pieces.KING -> 100
        else -> 0
    }

    /** All fully legal moves for the side to move. */
    fun generateLegalMoves(): List<Move> {
        val pseudo = generatePseudoLegalMoves()
        if (pseudo.isEmpty()) return emptyList()
        val legal = ArrayList<Move>(pseudo.size)
        val us = side
        for (move in pseudo) {
            val undo = makeMove(move)
            val leavesKingInCheck = isSquareAttacked(kingSquare(us), side)
            unmakeMove(move, undo)
            if (!leavesKingInCheck) legal.add(move)
        }
        return legal
    }

    private fun generatePseudoLegalMoves(): List<Move> {
        val moves = ArrayList<Move>(64)
        val us = side
        for (square in 0..127) {
            if (square and 0x88 != 0) continue
            val piece = squares[square]
            if (piece == Pieces.EMPTY || Pieces.side(piece) != us) continue
            when (Pieces.type(piece)) {
                Pieces.PAWN -> addPawnMoves(square, us, moves)
                Pieces.KNIGHT -> addJumpMoves(square, us, KNIGHT_DELTAS, moves)
                Pieces.BISHOP -> addSlidingMoves(square, us, BISHOP_DELTAS, moves)
                Pieces.ROOK -> addSlidingMoves(square, us, ROOK_DELTAS, moves)
                Pieces.QUEEN -> addSlidingMoves(square, us, BISHOP_DELTAS + ROOK_DELTAS, moves)
                Pieces.KING -> addKingMoves(square, us, moves)
            }
        }
        return moves
    }

    private fun addJumpMoves(from: Int, us: Side, deltas: IntArray, moves: MutableList<Move>) {
        for (delta in deltas) {
            val to = from + delta
            if (!Sq.isValid(to)) continue
            val target = squares[to]
            if (target != Pieces.EMPTY && Pieces.side(target) == us) continue
            moves.add(Move(from = from, to = to))
        }
    }

    private fun addSlidingMoves(from: Int, us: Side, deltas: IntArray, moves: MutableList<Move>) {
        for (delta in deltas) {
            var to = from + delta
            while (Sq.isValid(to)) {
                val target = squares[to]
                if (target == Pieces.EMPTY) {
                    moves.add(Move(from = from, to = to))
                } else {
                    if (Pieces.side(target) != us) moves.add(Move(from = from, to = to))
                    break
                }
                to += delta
            }
        }
    }

    private fun addPawnMoves(from: Int, us: Side, moves: MutableList<Move>) {
        val direction = if (us == Side.WHITE) 16 else -16
        val startRank = if (us == Side.WHITE) 1 else 6
        val promotionRank = if (us == Side.WHITE) 7 else 0

        val one = from + direction
        if (Sq.isValid(one) && squares[one] == Pieces.EMPTY) {
            addPawnDestination(from, one, promotionRank, moves)
            if (Sq.rank(from) == startRank) {
                val two = from + direction * 2
                if (Sq.isValid(two) && squares[two] == Pieces.EMPTY) {
                    moves.add(Move(from = from, to = two, doublePush = true))
                }
            }
        }

        for (fileDelta in intArrayOf(-1, 1)) {
            val to = from + direction + fileDelta
            if (!Sq.isValid(to)) continue
            val target = squares[to]
            if (target != Pieces.EMPTY && Pieces.side(target) != us) {
                addPawnDestination(from, to, promotionRank, moves)
            } else if (to == epSquare && target == Pieces.EMPTY) {
                moves.add(Move(from = from, to = to, enPassant = true))
            }
        }
    }

    private fun addPawnDestination(from: Int, to: Int, promotionRank: Int, moves: MutableList<Move>) {
        if (Sq.rank(to) == promotionRank) {
            for (promotion in PROMOTION_PIECES) {
                moves.add(Move(from = from, to = to, promotion = promotion))
            }
        } else {
            moves.add(Move(from = from, to = to))
        }
    }

    private fun addKingMoves(from: Int, us: Side, moves: MutableList<Move>) {
        addJumpMoves(from, us, KING_DELTAS, moves)

        val homeRank = if (us == Side.WHITE) 0 else 7
        if (from != Sq.of(4, homeRank)) return
        val enemy = us.opposite()
        if (isSquareAttacked(from, enemy)) return

        val kingSideRight = if (us == Side.WHITE) Castling.WHITE_KING else Castling.BLACK_KING
        val queenSideRight = if (us == Side.WHITE) Castling.WHITE_QUEEN else Castling.BLACK_QUEEN

        if (castling and kingSideRight != 0) {
            val f = Sq.of(5, homeRank)
            val g = Sq.of(6, homeRank)
            val rookSquare = Sq.of(7, homeRank)
            val rook = squares[rookSquare]
            if (squares[f] == Pieces.EMPTY && squares[g] == Pieces.EMPTY &&
                Pieces.type(rook) == Pieces.ROOK && Pieces.side(rook) == us &&
                !isSquareAttacked(f, enemy) && !isSquareAttacked(g, enemy)
            ) {
                moves.add(Move(from = from, to = g, castle = true))
            }
        }

        if (castling and queenSideRight != 0) {
            val b = Sq.of(1, homeRank)
            val c = Sq.of(2, homeRank)
            val d = Sq.of(3, homeRank)
            val rookSquare = Sq.of(0, homeRank)
            val rook = squares[rookSquare]
            if (squares[b] == Pieces.EMPTY && squares[c] == Pieces.EMPTY && squares[d] == Pieces.EMPTY &&
                Pieces.type(rook) == Pieces.ROOK && Pieces.side(rook) == us &&
                !isSquareAttacked(d, enemy) && !isSquareAttacked(c, enemy)
            ) {
                moves.add(Move(from = from, to = c, castle = true))
            }
        }
    }

    /** K vs K, K+minor vs K, and K+B vs K+B with same-coloured bishops. */
    fun hasInsufficientMaterial(): Boolean {
        var knights = 0
        var bishops = 0
        var bishopSquareColour = -1
        var mixedBishopColours = false
        for (square in 0..127) {
            if (square and 0x88 != 0) continue
            val piece = squares[square]
            if (piece == Pieces.EMPTY) continue
            when (Pieces.type(piece)) {
                Pieces.KING -> Unit
                Pieces.KNIGHT -> knights++
                Pieces.BISHOP -> {
                    bishops++
                    val colour = if (Sq.sameColour(square)) 0 else 1
                    if (bishopSquareColour == -1) bishopSquareColour = colour
                    else if (bishopSquareColour != colour) mixedBishopColours = true
                }
                else -> return false
            }
        }
        if (knights == 0 && bishops == 0) return true
        if (knights == 1 && bishops == 0) return true
        if (bishops > 0 && knights == 0 && !mixedBishopColours) return true
        return false
    }

    fun positionKey(): String {
        val ep = if (epSquare != Sq.NONE && generateLegalMoves().any { it.enPassant }) {
            Sq.name(epSquare)
        } else {
            "-"
        }
        return buildString(80) {
            append(fenBoard())
            append(' ')
            append(if (side == Side.WHITE) 'w' else 'b')
            append(' ')
            append(castlingString())
            append(' ')
            append(ep)
        }
    }

    fun toFen(): String = buildString(90) {
        append(fenBoard())
        append(' ')
        append(if (side == Side.WHITE) 'w' else 'b')
        append(' ')
        append(castlingString())
        append(' ')
        append(if (epSquare == Sq.NONE) "-" else Sq.name(epSquare))
        append(' ')
        append(halfmoveClock)
        append(' ')
        append(fullmoveNumber)
    }

    private fun fenBoard(): String = buildString(80) {
        for (rank in 7 downTo 0) {
            var empty = 0
            for (file in 0..7) {
                val piece = squares[Sq.of(file, rank)]
                if (piece == Pieces.EMPTY) {
                    empty++
                } else {
                    if (empty > 0) {
                        append(empty)
                        empty = 0
                    }
                    if (Pieces.side(piece) == Side.WHITE) {
                        append(Pieces.letter(piece).uppercaseChar())
                    } else {
                        append(Pieces.letter(piece))
                    }
                }
            }
            if (empty > 0) append(empty)
            if (rank != 0) append('/')
        }
    }

    private fun castlingString(): String = buildString(4) {
        if (castling and Castling.WHITE_KING != 0) append('K')
        if (castling and Castling.WHITE_QUEEN != 0) append('Q')
        if (castling and Castling.BLACK_KING != 0) append('k')
        if (castling and Castling.BLACK_QUEEN != 0) append('q')
        if (castling == 0) append('-')
    }

    fun copy(): Board = Board(
        squares = squares.copyOf(),
        side = side,
        castling = castling,
        epSquare = epSquare,
        halfmoveClock = halfmoveClock,
        fullmoveNumber = fullmoveNumber,
    )

    /** Reference perft node count. Used by the correctness test suite. */
    fun perft(depth: Int): Long {
        if (depth == 0) return 1L
        val moves = generateLegalMoves()
        if (depth == 1) return moves.size.toLong()
        var nodes = 0L
        for (move in moves) {
            val undo = makeMove(move)
            nodes += perft(depth - 1)
            unmakeMove(move, undo)
        }
        return nodes
    }

    companion object {
        const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        val KNIGHT_DELTAS = intArrayOf(33, 31, 18, 14, -14, -18, -31, -33)
        val KING_DELTAS = intArrayOf(16, -16, 1, -1, 17, 15, -15, -17)
        val ROOK_DELTAS = intArrayOf(16, -16, 1, -1)
        val BISHOP_DELTAS = intArrayOf(17, 15, -15, -17)
        val PROMOTION_PIECES = intArrayOf(Pieces.QUEEN, Pieces.ROOK, Pieces.BISHOP, Pieces.KNIGHT)

        fun empty(): Board = fromFen(START_FEN)

        fun fromFen(fen: String): Board {
            val fields = fen.trim().split(Regex("\\s+"))
            require(fields.size >= 4) { "FEN needs at least 4 fields: $fen" }
            val squares = IntArray(128)
            val ranks = fields[0].split('/')
            require(ranks.size == 8) { "FEN board must have 8 ranks: $fen" }
            for ((index, rankText) in ranks.withIndex()) {
                val rank = 7 - index
                var file = 0
                for (ch in rankText) {
                    if (ch.isDigit()) {
                        file += ch - '0'
                        require(file <= 8) { "Too many files in FEN rank: $rankText" }
                    } else {
                        require(file < 8) { "Too many files in FEN rank: $rankText" }
                        val side = if (ch.isUpperCase()) Side.WHITE else Side.BLACK
                        val piece = Pieces.fromLetter(ch, side)
                        require(Pieces.type(piece) != Pieces.EMPTY) { "Invalid FEN piece: $ch" }
                        squares[Sq.of(file, rank)] = piece
                        file++
                    }
                }
                require(file == 8) { "FEN rank does not fill 8 files: $rankText" }
            }

            val side = when (fields[1]) {
                "w" -> Side.WHITE
                "b" -> Side.BLACK
                else -> throw IllegalArgumentException("Invalid FEN side: ${fields[1]}")
            }

            var castling = 0
            if (fields[2] != "-") {
                for (ch in fields[2]) {
                    when (ch) {
                        'K' -> castling = castling or Castling.WHITE_KING
                        'Q' -> castling = castling or Castling.WHITE_QUEEN
                        'k' -> castling = castling or Castling.BLACK_KING
                        'q' -> castling = castling or Castling.BLACK_QUEEN
                        else -> throw IllegalArgumentException("Invalid castling field: ${fields[2]}")
                    }
                }
            }

            val ep = if (fields[3] == "-") Sq.NONE else {
                val square = Sq.parse(fields[3])
                require(square != Sq.NONE) { "Invalid en-passant square: ${fields[3]}" }
                square
            }

            val board = Board(
                squares = squares,
                side = side,
                castling = castling,
                epSquare = ep,
                halfmoveClock = fields.getOrNull(4)?.toIntOrNull() ?: 0,
                fullmoveNumber = fields.getOrNull(5)?.toIntOrNull() ?: 1,
            )
            require(board.whiteKing != -1) { "FEN has no white king: $fen" }
            require(board.blackKing != -1) { "FEN has no black king: $fen" }
            return board
        }
    }
}

/** Deterministic Zobrist hashing for repetition detection and future TT use. */
object Zobrist {
    private val random = java.util.Random(0x5DEECE66DL)
    private val pieceSquare = Array(32) { LongArray(128) { random.nextLong() } }
    private val sideKey = random.nextLong()
    private val castlingKeys = LongArray(16) { random.nextLong() }
    private val epFileKeys = LongArray(8) { random.nextLong() }

    fun hash(board: Board): Long {
        var hash = 0L
        for (square in 0..127) {
            if (square and 0x88 != 0) continue
            val piece = board.squares[square]
            if (piece != Pieces.EMPTY) hash = hash xor pieceSquare[piece][square]
        }
        if (board.side == Side.BLACK) hash = hash xor sideKey
        hash = hash xor castlingKeys[board.castling and 15]
        if (board.epSquare != Sq.NONE) hash = hash xor epFileKeys[Sq.file(board.epSquare)]
        return hash
    }
}
