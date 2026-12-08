package com.gmaster.app.domain.puzzle

import com.gmaster.app.domain.chess.Board
import com.gmaster.app.domain.chess.Move
import com.gmaster.app.domain.chess.Pieces
import com.gmaster.app.domain.chess.San
import com.gmaster.app.domain.chess.Side
import com.gmaster.app.domain.chess.Sq
import com.gmaster.app.domain.engine.UciProtocol

/**
 * The sixteen training buckets shown in the Puzzles tab. The [key] matches the
 * category column in the bundled seed CSV; changing one means regenerating the seed
 * (tools/import_lichess_puzzles.py) or the seed test will fail.
 */
enum class PuzzleCategory(
    val key: String,
    val title: String,
    val objective: String,
    val hint: String,
) {
    MATE_1("mateIn1", "Mate in 1", "Mate in 1", "Every escape square and every line must be covered."),
    MATE_2("mateIn2", "Mate in 2", "Mate in 2", "Start with a forcing check or sacrifice, then mate."),
    MATE_3("mateIn3", "Mate in 3", "Mate in 3", "Force the king into a tighter net, one check at a time."),
    FORK("fork", "Forks", "Win material with a fork", "One move can attack two targets at once."),
    PIN("pin", "Pins", "Exploit the pin", "A pinned piece cannot run; attack what it defends."),
    SKEWER("skewer", "Skewers", "Win with a skewer", "Attack the more valuable piece so it must move."),
    DISCOVERED_ATTACK(
        "discoveredAttack",
        "Discovered attacks",
        "Unleash a discovered attack",
        "Move one piece so the piece behind it attacks.",
    ),
    DEFLECTION(
        "deflection",
        "Deflections",
        "Deflect the defender",
        "Force the key defender away from its duty.",
    ),
    REMOVE_DEFENDER(
        "capturingDefender",
        "Remove the defender",
        "Remove the defender",
        "Capture or chase the piece that guards the target.",
    ),
    SACRIFICE("sacrifice", "Sacrifices", "Find the sacrifice", "Give material to break the defence."),
    DEFENCE(
        "defensiveMove",
        "Defensive tactics",
        "Find the best defence",
        "You may be worse; find the move that holds everything together.",
    ),
    ENDGAME("endgame", "Endgame technique", "Convert the endgame", "King activity and pawn races decide this."),
    QUIET_MOVE("quietMove", "Positional puzzles", "Find the quiet move", "No check, no capture: improve the worst piece."),
    OPENING("opening", "Opening traps", "Punish the opening", "Look for a tactical flaw in the opening setup."),
    VERY_LONG(
        "veryLong",
        "Advanced calculation",
        "Calculate the long line",
        "The first move is only the start; calculate the whole forcing line.",
    ),
    MASTER("master", "Grandmaster positions", "Find the master move", "Look for a small, forcing idea a strong player would find."),
    ;

    val isMate: Boolean get() = this == MATE_1 || this == MATE_2 || this == MATE_3

    companion object {
        fun fromKey(key: String): PuzzleCategory? = entries.firstOrNull { it.key == key }
    }
}

/**
 * One verified puzzle. [fen] is already the position the solver sees: the opponent's
 * setup move has been applied. [moves] therefore starts with the solver's move and
 * alternates. [san] mirrors [moves] for display and coaching.
 */
data class Puzzle(
    val id: String,
    val fen: String,
    val moves: List<String>,
    val rating: Int,
    val category: PuzzleCategory,
    val themes: List<String>,
    val san: List<String>,
    val setupSan: String,
    val solverSide: Side,
) {
    /** Number of moves the student must find (opponent replies excluded). */
    val solverMoveCount: Int get() = (moves.size + 1) / 2

    val solutionLine: String get() = san.joinToString(" ")

    /** A stable coach for this puzzle, so rotating through puzzles rotates coaches. */
    val coachIndex: Int
        get() = (id.hashCode() and 0x7fffffff) % com.gmaster.app.domain.model.CoachId.entries.size
}

/**
 * Parses the gzipped CSV asset produced by tools/import_lichess_puzzles.py.
 * A malformed row is skipped rather than crashing the Puzzles tab. The seed test
 * asserts that a production asset never contains skipped rows.
 */
object PuzzleSeed {

    const val ASSET_PATH = "puzzles/gmaster_puzzles.dat"
    const val EXPECTED_COLUMNS = 9

    fun load(assetStream: java.io.InputStream): SeedResult {
        val reader = java.util.zip.GZIPInputStream(assetStream).bufferedReader()
        return parse(reader.readLines())
    }

    fun parse(lines: List<String>): SeedResult {
        val puzzles = mutableListOf<Puzzle>()
        var skipped = 0
        lines.forEachIndexed { index, raw ->
            if (index == 0 || raw.isBlank()) return@forEachIndexed
            val columns = raw.split(',')
            if (columns.size != EXPECTED_COLUMNS) {
                skipped++
                return@forEachIndexed
            }
            val category = PuzzleCategory.fromKey(columns[4])
            val solver = when (columns[8]) {
                "w" -> Side.WHITE
                "b" -> Side.BLACK
                else -> null
            }
            val moves = columns[2].split(' ').filter { it.isNotBlank() }
            val san = columns[6].split(' ').filter { it.isNotBlank() }
            val rating = columns[3].toIntOrNull()
            if (category == null || solver == null || rating == null || moves.isEmpty()) {
                skipped++
                return@forEachIndexed
            }
            puzzles += Puzzle(
                id = columns[0],
                fen = columns[1],
                moves = moves,
                rating = rating,
                category = category,
                themes = columns[5].split(' ').filter { it.isNotBlank() },
                san = san,
                setupSan = columns[7],
                solverSide = solver,
            )
        }
        return SeedResult(puzzles = puzzles, skipped = skipped)
    }

    data class SeedResult(val puzzles: List<Puzzle>, val skipped: Int)
}

/** One applied move in a puzzle line. */
data class PuzzleStep(val move: Move, val san: String, val by: Side)

sealed interface PuzzleMoveResult {
    /** The solver's move is part of the solution and was applied. */
    data class Correct(
        val step: PuzzleStep,
        val awaitingReply: Boolean,
        val solved: Boolean,
    ) : PuzzleMoveResult

    /** A legal move that is not the puzzle's continuation. [checkmate] marks a valid
     * alternative mate, which Lichess explicitly allows for mate-in-one puzzles. */
    data class Wrong(val san: String) : PuzzleMoveResult

    data object Illegal : PuzzleMoveResult
}

/**
 * A single puzzle attempt. Pure rules logic: the ViewModel drives timing, coaching and
 * persistence, while this class decides which moves are correct.
 *
 * The first move of [Puzzle.moves] belongs to the solver. Opponent replies are part of
 * the stored line and are applied after a short delay by the caller.
 */
class PuzzleSession(val puzzle: Puzzle) {

    var board: Board = Board.fromFen(puzzle.fen)
        private set

    val solverSide: Side = board.side

    private var index = 0
    private val steps = mutableListOf<PuzzleStep>()
    val appliedSteps: List<PuzzleStep> get() = steps

    var solved: Boolean = false
        private set
    var revealed: Boolean = false
        private set
    var wrongAttempts: Int = 0
        private set
    var hintLevel: Int = 0
        private set

    /** True after the solver moved and the stored opponent reply is still pending. */
    val awaitingReply: Boolean
        get() = !solved && !revealed && index < puzzle.moves.size && index % 2 == 1

    val expectedMove: Move?
        get() = if (index < puzzle.moves.size) {
            UciProtocol.toMove(puzzle.moves[index], board.generateLegalMoves())
        } else {
            null
        }

    /** 1-based solver move number, clamped to the number of moves in the line. */
    val solverMoveNumber: Int get() = (index / 2) + 1

    fun legalMoves(): List<Move> = if (solved || revealed) emptyList() else board.generateLegalMoves()

    fun legalMovesFrom(square: Int): List<Move> = legalMoves().filter { it.from == square }

    fun movableSquares(): Set<Int> = legalMoves().mapTo(HashSet()) { it.from }

    /** Applies the student's move. A wrong move is not applied, so retry is instant. */
    fun playPlayerMove(move: Move): PuzzleMoveResult {
        if (solved || revealed || awaitingReply) return PuzzleMoveResult.Illegal
        val legal = board.generateLegalMoves()
        val exact = legal.firstOrNull {
            it.from == move.from && it.to == move.to && it.promotion == move.promotion
        } ?: return PuzzleMoveResult.Illegal
        val san = San.of(board, exact, legal)
        val expected = expectedMove
        val nullMove = board.makeMove(exact)
        val checkmate = board.isInCheck(board.side) && board.generateLegalMoves().isEmpty()
        board.unmakeMove(exact, nullMove)

        val isExpected = expected != null &&
            expected.from == exact.from &&
            expected.to == exact.to &&
            expected.promotion == exact.promotion
        // Lichess documents that any mating move wins a mate-in-one puzzle.
        if (!isExpected && !(checkmate && puzzle.category.isMate)) {
            wrongAttempts++
            return PuzzleMoveResult.Wrong(san)
        }

        apply(exact, san)
        solved = checkmate || index >= puzzle.moves.size
        return PuzzleMoveResult.Correct(
            step = steps.last(),
            awaitingReply = awaitingReply,
            solved = solved,
        )
    }

    /** Applies the stored opponent reply after the solver's correct move. */
    fun applyOpponentReply(): PuzzleStep? {
        if (!awaitingReply) return null
        val legal = board.generateLegalMoves()
        val move = UciProtocol.toMove(puzzle.moves[index], legal) ?: return null
        val storedSan = puzzle.san.getOrNull(index)
        val san = storedSan ?: San.of(board, move, legal)
        apply(move, san)
        solved = board.isInCheck(board.side) && board.generateLegalMoves().isEmpty()
        return steps.last()
    }

    fun reveal() {
        revealed = true
    }

    /** Returns the current hint line and advances the hint counter. */
    fun hint(): String {
        hintLevel = (hintLevel + 1).coerceAtMost(2)
        return when (hintLevel) {
            1 -> puzzle.category.hint
            else -> {
                val move = expectedMove
                if (move == null) {
                    "The line is complete."
                } else {
                    val piece = board.pieceAt(move.from)
                    val name = when (Pieces.type(piece)) {
                        Pieces.PAWN -> "pawn"
                        Pieces.KNIGHT -> "knight"
                        Pieces.BISHOP -> "bishop"
                        Pieces.ROOK -> "rook"
                        Pieces.QUEEN -> "queen"
                        Pieces.KING -> "king"
                        else -> "piece"
                    }
                    "The key $name starts on ${Sq.name(move.from)}."
                }
            }
        }
    }

    fun reset() {
        board = Board.fromFen(puzzle.fen)
        index = 0
        steps.clear()
        solved = false
        revealed = false
        wrongAttempts = 0
        hintLevel = 0
    }

    private fun apply(move: Move, san: String) {
        val mover = board.side
        board.makeMove(move)
        steps += PuzzleStep(move, san, mover)
        index++
    }

    /** The SAN line of the whole solution, for the explanation dialog. */
    fun solutionText(): String = puzzle.san.joinToString(" ")

    val lastMove: Move? get() = steps.lastOrNull()?.move
}
