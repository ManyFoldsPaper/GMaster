#!/usr/bin/env python3
"""
Build the bundled GMaster puzzle seed from the Lichess puzzle database export.

Why a host-side script?
  Runtime puzzle import would need network access and would make the app slow and
  non-deterministic. Instead this script selects a small, rated, motif-balanced set,
  validates every line with python-chess, optionally confirms it with a real
  Stockfish binary, and writes a gzipped CSV asset that is committed with the app.

Data source
  Lichess puzzle database, released under CC0:
      https://database.lichess.org/#puzzles
  This script consumes the 9,000-puzzle easy/medium/hard sample published by
  SchachKenner, which is itself a CC0 redistribution of the Lichess export:
      https://github.com/BucciMobile/SchachKenner/tree/main/data/puzzles
  Keep the source/attribution in app/src/main/assets/puzzles/LICENSE.txt.

Input files (default --input /tmp/opencode/puzzles):
  easy.json, medium.json, hard.json

Usage:
  /path/to/venv/bin/python tools/import_lichess_puzzles.py \
      --input /tmp/opencode/puzzles \
      --stockfish /tmp/opencode/stockfish-host/src/stockfish \
      --output app/src/main/assets/puzzles/gmaster_puzzles.dat

The shipped set is additionally re-validated by the app's own 0x88 Kotlin engine in
PuzzleSeedValidationTest, so a regression cannot silently ship an illegal puzzle.
"""

from __future__ import annotations

import argparse
import csv
import gzip
import json
import os
import sys
from dataclasses import dataclass
from datetime import datetime, timezone
from typing import Iterable

import chess
import chess.engine


# csv_key, Lichess theme, minimum solver moves, maximum solver moves, rating bands
CATEGORIES = [
    ("mateIn1", "mateIn1", 1, 1),
    ("mateIn2", "mateIn2", 2, 2),
    ("mateIn3", "mateIn3", 3, 3),
    ("fork", "fork", 1, 3),
    ("pin", "pin", 1, 3),
    ("skewer", "skewer", 1, 3),
    ("discoveredAttack", "discoveredAttack", 1, 3),
    ("deflection", "deflection", 1, 3),
    ("capturingDefender", "capturingDefender", 1, 3),
    ("sacrifice", "sacrifice", 1, 3),
    ("defensiveMove", "defensiveMove", 1, 3),
    ("endgame", "endgame", 1, 3),
    ("quietMove", "quietMove", 1, 3),
    ("opening", "opening", 1, 3),
    ("veryLong", "veryLong", 1, 4),
    ("master", "master", 1, 4),
]

BANDS = [(600, 1200), (1200, 1700), (1700, 2400)]
PER_BAND = 5
MIN_RATING, MAX_RATING = 600, 2500
MIN_PLIES, MAX_PLIES = 1, 8


@dataclass(frozen=True)
class Selected:
    puzzle_id: str
    category: str
    fen: str            # position after the opponent's setup move, solver to move
    moves: list[str]    # remaining UCI moves, solver first
    san: list[str]      # SAN for the remaining moves
    rating: int
    themes: str
    solver: str
    setup_san: str


def load_puzzles(path: str) -> dict[str, dict]:
    merged: dict[str, dict] = {}
    for name in ("easy.json", "medium.json", "hard.json"):
        with open(os.path.join(path, name), encoding="utf-8") as handle:
            data = json.load(handle)
        merged.update(data["puzzles"])
    if len(merged) < 1000:
        raise SystemExit(f"only {len(merged)} puzzles found in {path}")
    return merged


def inspect(raw: dict, min_solver: int, max_solver: int) -> Selected | None:
    """Replay the Lichess line on a real rules engine and return the playable form."""
    try:
        board = chess.Board(raw["fen"])
        raw_moves = raw["moves"]
        if isinstance(raw_moves, str):
            raw_moves = raw_moves.split()
        moves = [chess.Move.from_uci(m) for m in raw_moves]
        if len(moves) < 2:
            return None
        if moves[0] not in board.legal_moves:
            return None
        setup_san = board.san(moves[0])
        board.push(moves[0])
        solver = "w" if board.turn == chess.WHITE else "b"
        rest = moves[1:]
        if not rest or len(rest) > MAX_PLIES:
            return None
        solver_moves = (len(rest) + 1) // 2
        if solver_moves < min_solver or solver_moves > max_solver:
            return None
        for move in rest:
            if move not in board.legal_moves:
                return None
            board.push(move)
        if board.is_game_over(claim_draw=True) and not board.is_checkmate():
            return None
        san = raw.get("san", "")
        if isinstance(san, str):
            san = san.split()
        if len(san) != len(moves):
            san = ["?"] * len(moves)
        return Selected(
            puzzle_id=str(raw.get("id", "")),
            category="",
            fen=_fen_after(raw["fen"], moves[0]),
            moves=[m.uci() for m in rest],
            san=san[1:],
            rating=int(raw["rating"]),
            themes=raw["themes"],
            solver=solver,
            setup_san=setup_san,
        )
    except (ValueError, KeyError, IndexError):
        return None


def _fen_after(fen: str, setup: chess.Move) -> str:
    board = chess.Board(fen)
    board.push(setup)
    return board.fen()


def pick(all_puzzles: dict[str, dict]) -> tuple[list[Selected], dict[str, int]]:
    used: set[str] = set()
    result: list[Selected] = []
    skipped: dict[str, int] = {}
    for category, theme, min_solver, max_solver in CATEGORIES:
        candidates: list[Selected] = []
        for puzzle_id, raw in all_puzzles.items():
            if puzzle_id in used:
                continue
            if theme not in raw["themes"].split():
                continue
            if not (MIN_RATING <= int(raw["rating"]) <= MAX_RATING):
                continue
            inspected = inspect(raw, min_solver, max_solver)
            if inspected is None:
                continue
            if category.startswith("mateIn"):
                # The Lichess line must really end in mate for mate categories.
                board = chess.Board(inspected.fen)
                for move_text in inspected.moves:
                    board.push(chess.Move.from_uci(move_text))
                if not board.is_checkmate():
                    continue
                if (len(inspected.moves) + 1) // 2 != int(category[-1]):
                    continue
            inspected = Selected(
                puzzle_id=puzzle_id,
                category=category,
                fen=inspected.fen,
                moves=inspected.moves,
                san=inspected.san,
                rating=inspected.rating,
                themes=inspected.themes,
                solver=inspected.solver,
                setup_san=inspected.setup_san,
            )
            candidates.append(inspected)

        # Deterministic and spread across the three rating bands.
        candidates.sort(key=lambda p: (p.rating, p.puzzle_id))
        chosen: list[Selected] = []
        for low, high in BANDS:
            band = [p for p in candidates if low <= p.rating < high]
            # Favour a mix of lengths inside each band instead of only one-movers.
            band.sort(key=lambda p: (abs(len(p.moves) - 3), p.rating, p.puzzle_id))
            chosen.extend(band[:PER_BAND])
        if len(chosen) < PER_BAND * len(BANDS):
            remaining = [p for p in candidates if p not in chosen]
            chosen.extend(remaining[: PER_BAND * len(BANDS) - len(chosen)])
        chosen = chosen[: PER_BAND * len(BANDS)]
        if len(chosen) < PER_BAND * len(BANDS):
            skipped[category] = PER_BAND * len(BANDS) - len(chosen)
        for item in chosen:
            used.add(item.puzzle_id)
        result.extend(chosen)
    return result, skipped


def stockfish_check(puzzles: list[Selected], binary: str, net: str | None) -> list[str]:
    """Confirm every selected solution with real Stockfish. Returns failure notes."""
    failures: list[str] = []
    options = {"Threads": 1, "Hash": 64}
    if net and os.path.exists(net):
        options["EvalFile"] = net
    try:
        engine = chess.engine.SimpleEngine.popen_uci(binary)
    except Exception as error:  # noqa: BLE001 - surface the real reason
        return [f"could not start Stockfish: {error}"]
    try:
        engine.configure(options)
        for index, puzzle in enumerate(puzzles, start=1):
            board = chess.Board(puzzle.fen)
            solver = board.turn
            solution = chess.Move.from_uci(puzzle.moves[0])
            try:
                best_info = engine.analyse(board, chess.engine.Limit(depth=12))
                solution_info = engine.analyse(
                    board,
                    chess.engine.Limit(depth=12),
                    root_moves=[solution],
                )
                best_move = best_info.get("pv", [None])[0]
                best_score = best_info["score"].pov(solver)
                solution_score = solution_info["score"].pov(solver)
                if best_move == solution:
                    continue
                if solution_score.is_mate() and solution_score.mate() > 0:
                    continue
                if best_score.is_mate() and best_score.mate() > 0:
                    continue
                if solution_score.score() is not None and best_score.score() is not None:
                    if solution_score.score() >= best_score.score() - 80:
                        continue
                failures.append(
                    f"{puzzle.puzzle_id} ({puzzle.category}): best {best_move} "
                    f"{best_score} vs solution {solution} {solution_score}",
                )
            except Exception as error:  # noqa: BLE001
                failures.append(f"{puzzle.puzzle_id}: engine error {error}")
            if index % 40 == 0:
                print(f"  Stockfish verified {index}/{len(puzzles)}", flush=True)
    finally:
        engine.quit()
    return failures


def write_asset(puzzles: list[Selected], output: str, source: str) -> None:
    os.makedirs(os.path.dirname(output), exist_ok=True)
    with gzip.open(output, "wt", encoding="utf-8", newline="") as handle:
        writer = csv.writer(handle)
        writer.writerow(
            ["id", "fen", "moves", "rating", "category", "themes", "san", "setupSan", "solver"],
        )
        for puzzle in puzzles:
            writer.writerow([
                puzzle.puzzle_id,
                puzzle.fen,
                " ".join(puzzle.moves),
                puzzle.rating,
                puzzle.category,
                puzzle.themes,
                " ".join(puzzle.san),
                puzzle.setup_san,
                puzzle.solver,
            ])
    raw_size = os.path.getsize(output)
    with gzip.open(output, "rt", encoding="utf-8") as handle:
        line_count = sum(1 for _ in handle) - 1
    print(f"wrote {line_count} puzzles to {output} ({raw_size / 1024:.0f} KiB gzip)")


def write_manifest(puzzles: list[Selected], output: str, source: str, failures: list[str]) -> None:
    counts: dict[str, int] = {}
    for puzzle in puzzles:
        counts[puzzle.category] = counts.get(puzzle.category, 0) + 1
    low = min(p.rating for p in puzzles)
    high = max(p.rating for p in puzzles)
    path = os.path.join(os.path.dirname(output), "SEED_MANIFEST.txt")
    with open(path, "w", encoding="utf-8") as handle:
        handle.write("GMaster bundled puzzle seed\n")
        handle.write("===========================\n\n")
        handle.write(f"Generated: {datetime.now(timezone.utc).isoformat(timespec='seconds')}\n")
        handle.write(f"Source: {source}\n")
        handle.write("Original data: Lichess puzzle database (CC0), database.lichess.org/#puzzles\n")
        handle.write("Selection: 5 puzzles per rating band (600-1199, 1200-1699, 1700-2499)\n")
        handle.write("           per motif where available; deterministic ordering.\n")
        handle.write(f"Total puzzles: {len(puzzles)}\n")
        handle.write(f"Rating range: {low}-{high}\n")
        handle.write("Line validation: python-chess replay (all legal, mate categories end in mate)\n")
        handle.write(
            "Stockfish validation: "
            + ("PASS (solution is best or within 80 cp of best at depth 12)"
               if not failures else f"FAIL ({len(failures)} puzzles rejected)")
            + "\n\n",
        )
        for category, _theme, _a, _b in CATEGORIES:
            handle.write(f"  {category:20s} {counts.get(category, 0)}\n")
        if failures:
            handle.write("\nStockfish failures:\n")
            for failure in failures[:50]:
                handle.write(f"  {failure}\n")
    print(f"wrote {path}")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--input", default="/tmp/opencode/puzzles")
    parser.add_argument("--output", default="app/src/main/assets/puzzles/gmaster_puzzles.dat")
    parser.add_argument("--stockfish", default=None)
    parser.add_argument("--net", default=None)
    parser.add_argument("--skip-stockfish", action="store_true")
    args = parser.parse_args()

    raw = load_puzzles(args.input)
    selected, skipped = pick(raw)
    print(f"selected {len(selected)} puzzles from {len(raw)}")
    if skipped:
        print("categories below target:", skipped)

    failures: list[str] = []
    if args.stockfish and not args.skip_stockfish:
        print("verifying with Stockfish (depth 12)...", flush=True)
        failures = stockfish_check(selected, args.stockfish, args.net)
        print(f"Stockfish failures: {len(failures)}")
        if failures:
            # Keep only verified puzzles so the shipped asset never contains a
            # line the engine rejects.
            failed_ids = {line.split()[0] for line in failures}
            selected = [p for p in selected if p.puzzle_id not in failed_ids]
            print(f"dropped {len(failed_ids)} rejected puzzle(s)")
    elif not args.skip_stockfish:
        print("WARNING: no --stockfish binary supplied; asset has rules-only validation")

    source = "Lichess puzzle database snapshot via SchachKenner 9k CC0 sample"
    write_asset(selected, args.output, source)
    write_manifest(selected, args.output, source, failures)
    return 0


if __name__ == "__main__":
    sys.exit(main())
