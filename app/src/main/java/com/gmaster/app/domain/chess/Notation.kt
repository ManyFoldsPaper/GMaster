package com.gmaster.app.domain.chess

/**
 * Standard Algebraic Notation (SAN) writer.
 *
 * SAN depends on the legal moves available in the position, so callers must pass
 * the generator result they already have (the board is never mutated here).
 */
object San {
    fun of(
        board: Board,
        move: Move,
        legalMoves: List<Move> = board.generateLegalMoves(),
    ): String {
        if (move.castle) {
            val base = if (Sq.file(move.to) == 6) "O-O" else "O-O-O"
            return base + suffix(board, move)
        }

        val piece = board.pieceAt(move.from)
        val type = Pieces.type(piece)
        val isCapture = board.pieceAt(move.to) != Pieces.EMPTY || move.enPassant
        val destination = Sq.name(move.to)
        val promotion = if (move.promotion != 0) {
            "=" + Pieces.letter(move.promotion).uppercaseChar()
        } else {
            ""
        }

        val prefix = if (type == Pieces.PAWN) {
            if (isCapture) "${'a' + Sq.file(move.from)}x" else ""
        } else {
            val letter = Pieces.letter(piece).uppercaseChar()
            val disambiguation = disambiguate(board, move, type, legalMoves)
            buildString {
                append(letter)
                append(disambiguation)
                if (isCapture) append('x')
            }
        }

        return prefix + destination + promotion + suffix(board, move)
    }

    private fun disambiguate(
        board: Board,
        move: Move,
        type: Int,
        legalMoves: List<Move>,
    ): String {
        val rivals = legalMoves.filter {
            it.to == move.to && it.from != move.from &&
                Pieces.type(board.pieceAt(it.from)) == type
        }
        if (rivals.isEmpty()) return ""

        val sameFile = rivals.any { Sq.file(it.from) == Sq.file(move.from) }
        val sameRank = rivals.any { Sq.rank(it.from) == Sq.rank(move.from) }

        return when {
            !sameFile -> "${'a' + Sq.file(move.from)}"
            !sameRank -> "${'1' + Sq.rank(move.from)}"
            else -> Sq.name(move.from)
        }
    }

    private fun suffix(board: Board, move: Move): String {
        val after = board.copy()
        after.makeMove(move)
        val inCheck = after.isInCheck(after.side)
        if (!inCheck) return ""
        return if (after.generateLegalMoves().isEmpty()) "#" else "+"
    }
}

/** Utilities for wrapping SAN moves into a PGN-compatible text block. */
object Pgn {    fun resultString(status: GameStatus): String = when (status) {
        is GameStatus.Checkmate -> if (status.winner == Side.WHITE) "1-0" else "0-1"
        is GameStatus.Resigned -> if (status.winner == Side.WHITE) "1-0" else "0-1"
        is GameStatus.Timeout -> if (status.winner == Side.WHITE) "1-0" else "0-1"
        GameStatus.Stalemate,
        GameStatus.DrawFiftyMove,
        GameStatus.DrawRepetition,
        GameStatus.DrawInsufficientMaterial,
        -> "1/2-1/2"
        GameStatus.Ongoing,
        GameStatus.Check,
        -> "*"
    }

    fun movesText(sans: List<String>, result: String): String = buildString {
        if (sans.isEmpty()) {
            append(result)
            return@buildString
        }
        var moveNumber = 1
        var index = 0
        while (index < sans.size) {
            append(moveNumber).append(". ")
            append(sans[index])
            if (index + 1 < sans.size) {
                append(' ').append(sans[index + 1])
            }
            append(' ')
            index += 2
            moveNumber++
        }
        append(result)
    }
}

/** UCI coordinate moves, e.g. `e2e4` or `e7e8q`. */
object Uci {
    fun parse(text: String): Move? {
        val trimmed = text.trim()
        if (trimmed.length < 4 || trimmed.length > 5) return null
        val from = Sq.parse(trimmed.substring(0, 2))
        val to = Sq.parse(trimmed.substring(2, 4))
        if (from == Sq.NONE || to == Sq.NONE) return null
        val promotion = if (trimmed.length == 5) {
            when (trimmed[4].lowercaseChar()) {
                'q' -> Pieces.QUEEN
                'r' -> Pieces.ROOK
                'b' -> Pieces.BISHOP
                'n' -> Pieces.KNIGHT
                else -> return null
            }
        } else {
            0
        }
        return Move(from = from, to = to, promotion = promotion)
    }
}

/**
 * Minimal but strict PGN reader. It replays SAN tokens against the legal move
 * generator instead of trusting the notation, so an illegal or corrupted game
 * fails loudly.
 */
object PgnReader {
    data class Parsed(val headers: Map<String, String>, val tokens: List<String>)

    fun parse(text: String): Parsed {
        val headers = mutableMapOf<String, String>()
        Regex("""\[(\w+)\s+"([^"]*)"\]""").findAll(text).forEach {
            headers[it.groupValues[1]] = it.groupValues[2]
        }

        var body = text.replace(Regex("\\{[^}]*}"), " ")
        // Remove variations, including the common single level of nesting.
        repeat(2) { body = body.replace(Regex("\\([^()]*\\)"), " ") }
        body = body.lineSequence()
            .map { line -> line.substringBefore(';') }
            .joinToString(" ")
        body = body.replace(Regex("\\$\\d+"), " ")
        body = Regex("""\[(\w+)\s+"([^"]*)"\]""").replace(body, " ")

        val tokens = body.split(Regex("\\s+"))
            .map { it.trim() }
            .map { it.replace(Regex("^\\d+\\.+"), "") }
            .filter { it.isNotEmpty() }
            .filterNot { it == "1-0" || it == "0-1" || it == "1/2-1/2" || it == "*" }
        return Parsed(headers, tokens)
    }

    fun replay(
        pgn: String,
        timeControl: com.gmaster.app.domain.model.TimeControl =
            com.gmaster.app.domain.model.TimeControl.UNLIMITED,
    ): Result<com.gmaster.app.domain.game.ChessGame> {
        val parsed = parse(pgn)
        val startFen = parsed.headers["FEN"] ?: Board.START_FEN
        val game = try {
            com.gmaster.app.domain.game.ChessGame(timeControl, startFen)
        } catch (error: IllegalArgumentException) {
            return Result.failure(error)
        }

        for ((index, token) in parsed.tokens.withIndex()) {
            if (game.isOver) break
            val wanted = normalizeSan(token)
            val legal = game.board.generateLegalMoves()
            val match = legal.firstOrNull { normalizeSan(San.of(game.board, it, legal)) == wanted }
                ?: return Result.failure(
                    IllegalArgumentException(
                        "Illegal or unreadable move '${token}' at token ${index + 1}",
                    ),
                )
            game.play(match, nowMillis = 0L)
        }
        return Result.success(game)
    }

    private fun normalizeSan(text: String): String = text
        .replace("0-0-0", "O-O-O")
        .replace("0-0", "O-O")
        .replace("e.p.", "")
        .replace("=", "")
        .replace(Regex("[+#!?]"), "")
        .trim()
}
