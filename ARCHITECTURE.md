# GMaster — Architecture

Status: **Phase 7 implemented (verified offline puzzles, progress and spaced repetition)**
Last updated: 2026-12-08

This document describes the architecture and the decisions actually implemented so far.
Future sections remain a working design, not a claim that every feature exists. Phase 3
has added the engine packages described below. Implementation changes are
recorded in `DEVELOPMENT_LOG.md` and, when significant, as ADRs at the end of this file.

## 1. Design principles

1. **Correctness before personality.** The rules engine and Stockfish decide what is
   true; coaches decide how to say it.
2. **Offline by default.** No feature requires a server. Avoid requesting the
   `INTERNET` permission unless a future optional download feature genuinely needs it.
3. **Single source of truth.** One immutable chess position model is used by the board,
   puzzles, lessons, analysis, and battles.
4. **Bounded work.** Engine searches have depth/node/time budgets; nothing heavy runs
   on the main thread; the app must remain usable on a 2–4 GB device.
5. **Testable seams.** Rules, engine protocol, dialogue facts, Elo estimation, and
   theme tokens are pure Kotlin and unit-testable without Android.
6. **Honest UI.** No fake numbers. If analysis has not run, show "not analyzed", not a
   placeholder accuracy.

## 2. Technology stack

| Layer | Choice | Reason |
| --- | --- | --- |
| Language | Kotlin 2.0.21 | Installed/cached; stable Compose compiler plugin |
| UI | Jetpack Compose + Material 3 (BOM 2024.12.01) | Modern native UI, theming control |
| Build | AGP 8.7.3, Gradle 8.13, JDK 17 | All present/cached; compatible combination |
| SDK | compileSdk 35, targetSdk 35, minSdk 24 | Installed platform 35; Android 7.0+ reach |
| Persistence | Room 2.6.1 (KSP) | Relational history/progress, migrations |
| Preferences | DataStore Preferences 1.1.1 | Async, transactional settings |
| Async | Coroutines + Flow | Standard, testable |
| Navigation | Navigation Compose 2.8.5 | Type-safe routes, single activity |
| Serialization | kotlinx.serialization 1.7.3 | Asset/lesson/JSON persistence |
| Engine | Stockfish (GPLv3) built with NDK 27 | Required strength and accuracy |
| Voice | Android `TextToSpeech` behind an abstraction | Offline-first, no cloud |
| DI | Manual `AppContainer` + ViewModel factories | Less build complexity/startup cost than Hilt |

Dependency versions live in `gradle/libs.versions.toml` from Phase 1 onward. No
dependency is upgraded without checking the installed JDK/AGP/Gradle compatibility.

## 3. Module and package layout

One Gradle module (`:app`) initially, organized by feature/clean-architecture packages.
A separate `:chess-core` module can be extracted later if build times justify it; the
package boundaries below keep that possible.

```
com.gmaster.app
├── GMasterApplication.kt          # AppContainer wiring
├── MainActivity.kt                # Single activity, edge-to-edge, nav host
├── domain
│   ├── chess                       # Pure Kotlin rules engine (no Android)
│   │   ├── ChessTypes.kt           # Side, Pieces, Sq, Move, GameStatus
│   │   ├── Board.kt                # 0x88 board, legal moves, make/unmake, perft
│   │   └── Notation.kt             # SAN, PGN writer/reader, UCI
│   ├── game
│   │   ├── ChessClock.kt           # Countdown, increment, flag detection
│   │   └── ChessGame.kt            # History, status, repetition, PGN, result
│   └── model                       # CoachId, Difficulty, TimeControl, ThemeId
├── data
│   ├── db                          # Room database, GameRecord entity + DAO
│   └── prefs                       # SettingsRepository (DataStore)
├── ui
│   ├── theme                       # Tokens, Chess.com-inspired default palette
│   ├── navigation                  # Seven destinations + game route
│   ├── components                  # ChessBoard, shared cards, dialogs helpers
│   ├── screens                     # Home, Play, Game, Puzzles, Learn,
│   │                               #   Coach Battles, Progress, Settings
│   └── viewmodel                   # Settings, Progress, Game ViewModels
└── di                              # AppContainer, ViewModel factories
```

Phase 3 adds `domain/engine` (UCI client), `data/engine` (binary installer/repository)
and analysis packages. Rules: UI never computes chess truth; it renders `GameUiState`
derived from `ChessGame`. Coaches never invent evaluations; they will receive
`DialogueEvent` facts produced by analysis.

## 4. Chess rules engine

### Representation (implemented)

- **0x88 board** (128 entries) for cheap off-board tests and simple attack scans.
  Chosen over bitboards for auditability and testability; performance is more than
  sufficient for one board at human speed.
- `Board` owns a mutable 0x88 array plus `Undo` snapshots for make/unmake, castling
  rights, en-passant square, halfmove clock, fullmove number and king squares.
- `Move`: from, to, promotion type, flags (en passant, castle, double push).
- `ChessGame`: start position + `PlayedMove` history (SAN, FEN before/after, clock
  snapshots) + status + repetition counts + PGN writer/importer.
- `Zobrist` hashing exists for future transposition tables. Repetition detection uses a
  position key (placement, side, castling, en passant only when a legal ep capture
  exists) so it is exact without relying on hash collision assumptions.
- `GameStatus` is a sealed type: Ongoing, Check, Checkmate, Stalemate, DrawFiftyMove,
  DrawRepetition, DrawInsufficientMaterial, Resigned, Timeout.

### Move generation

1. Generate pseudo-legal moves per piece.
2. Apply on a copy/undo stack.
3. Reject moves leaving own king in check.
4. Generate castling only when rights, empty squares, and attacked-square rules pass.
5. En passant removes the correct pawn; promotion produces four choices.
6. Detect check, checkmate, stalemate, threefold repetition (Zobrist), fifty-move,
   and insufficient material (K vs K, K+B vs K, K+N vs K, K+B vs K+B same color).

### Correctness gate

Perft is the acceptance test. Required reference results include:

- Start position: depth 1–5 (`20, 400, 8902, 197281, 4865609`).
- Kiwipete: depth 1–4 (`48, 2039, 97862, 4085603`).
- Position 3: depth 1–5; Position 4: depth 1–4; Position 5: depth 1–4.

CI runs a fast subset; a `perftFull` task runs the rest. A rules change cannot merge
without perft passing.

**Phase 2 result:** the JVM suite runs start-position depth 4 (197,281),
Kiwipete depth 3 (97,862), position 3 depth 4 (43,238), position 4 depth 3 (9,467),
position 5 depth 3 (62,379) and position 6 depth 3 (89,890), plus make/unmake
round-trips and special-move cases. All pass.

### SAN/PGN

SAN generation/parsing with disambiguation, checks, mates, castling, promotion,
comments, and variations (variations may be ignored for v1 but must not corrupt the
mainline). Round-trip tests on real games.

**Phase 2 implementation:** `San.of` generates disambiguated SAN with `+`/`#` suffixes;
`Pgn` writes headers and move text; `PgnReader` strips comments/variations/NAGs and
replays tokens against the legal move generator, so corrupt games fail explicitly.
UCI coordinate parsing is in `Uci`. Tests cover Scholar's mate, a FEN-start game,
promotions, checks and illegal input.

## 5. Stockfish integration

### Packaging

- Pin a Stockfish release (source + commit) and build with **NDK 27.0.12077973**.
- ABIs: `arm64-v8a` and `x86_64` required; `armeabi-v7a` optional after size testing.
- Build a standalone executable named `libstockfish.so` (so Android packages it as a
  native lib) plus the NNUE network as an asset.
- `android:extractNativeLibs="true"`; on first run `StockfishInstaller` copies the
  binary from `ApplicationInfo.nativeLibraryDir` to `filesDir/engine/stockfish`,
  sets executable permissions, verifies a `uci`/`isready` handshake, and records the
  engine version. If extraction/execution fails (SELinux/ABI), surface a clear error
  and disable engine features rather than crashing.
- Link libc++ statically if needed so no extra `.so` dependency is missing.
- License compliance: ship Stockfish source, build script, and GPL notice; the app is
  GPL-3.0-or-later.

### Protocol client

```
UI → EngineRepository → UciEngine (process)
                        ├── stdin: uci / setoption / position / go / stop / quit
                        └── stdout: id, option, info (depth, multipv, score cp/mate,
                                    pv), bestmove
```

- One engine process, accessed by a `Mutex`; requests are serialized.
- `Threads=1` (2 on capable devices), `Hash=16–64 MB` depending on memory class.
- `MultiPV` 3–5 for analysis/coach selection; `Skill Level`, `UCI_LimitStrength`,
  `UCI_Elo`, `EvalFile` configured per use case.
- `go` uses `depth`, `nodes`, or `movetime` budgets. UI never blocks; results arrive
  as `Flow<EngineLine>`.
- Cancellation: `stop`, drain until `bestmove`, then reuse. Watchdog restarts the
  process after a timeout or crash.
- Analysis is persisted with engine name/version, depth, MultiPV count, and timestamp
  so results are reproducible and auditable.

### Difficulty and style

Stockfish's `UCI_LimitStrength`/`UCI_Elo` only covers roughly 1320–3190. Below that,
use a controlled weakening ladder (Skill Level + node/depth caps + bounded choice
among MultiPV candidates). The selection is **not** uniform randomness: candidates
outside the level's centipawn-loss budget are discarded; among the rest, style weights
apply. This keeps moves legal and plausibly human for the target band.

Provisional ladder (to be measured in Phase 3 and calibrated in Phase 14):

| Target Elo | Skill | Depth cap | Node cap | MultiPV | cp-loss window | Randomness |
| ---: | ---: | ---: | ---: | ---: | ---: | --- |
| 100 | 0 | 2 | 1k | 6 | ≤ 600 | high |
| 200 | 0 | 3 | 2k | 5 | ≤ 500 | high |
| 300 | 1 | 4 | 3k | 5 | ≤ 450 | high |
| 400 | 2 | 5 | 5k | 4 | ≤ 400 | med-high |
| 500 | 4 | 6 | 8k | 4 | ≤ 350 | medium |
| 600 | 6 | 7 | 12k | 3 | ≤ 300 | medium |
| 700 | 8 | 8 | 18k | 3 | ≤ 250 | medium |
| 800 | 10 | 9 | 25k | 3 | ≤ 220 | low-med |
| 900 | 12 | 10 | 40k | 3 | ≤ 180 | low |
| 1000 | 14 | 11 | 60k | 3 | ≤ 150 | low |
| 1300 | UCI_Elo 1320 | 12 | 100k | 2 | — | none |
| 1500 | UCI_Elo 1500 | 13 | 120k | 2 | — | none |
| 1700 | UCI_Elo 1700 | 14 | 160k | 2 | — | none |
| 2000 | UCI_Elo 2000 | 16 | 250k | 2 | — | none |
| 2400 | UCI_Elo 2400 | 18 | 400k | 2 | — | none |
| 2700 | UCI_Elo 2700 | 20 | 700k | 1 | — | none |

This is a *starting hypothesis*. It will be measured with scripted self-play and
puzzle benchmarks; published numbers will include the method and caveats. No claim of
exact Elo calibration will be made.

**Style weights** (applied after engine legality/strength filtering):

- Tabeen: attack, initiative, king safety pressure, captures/checks, calculated risk.
- Matthew: development, center, structure, mobility, long-term safety.
- ManyFolds: best-eval fidelity, tactical precision, practical complexity, opening
  preparation.
- Radit: creativity/complexity, tactical motifs, surprising but sound moves.
- Ira: maximum strength; minimal deviation from best line (style affects commentary,
  not accuracy).

For a coach, the final score for candidate line `i` is:

```
score_i = normalized_eval_i + λ_difficulty * style_bonus_i
```

with `style_bonus` computed from static features (captures, checks, promotions,
castling, center control, development, king-ring pressure, pawn structure) and
`score_i` rejected if its centipawn loss exceeds the level's window.

## 6. Coach system

### Profiles

`CoachId` enum: `TABEEN`, `MATTHEW`, `MANYFOLDS`, `RADIT`, `IRA`. Each `CoachProfile`
holds: display name, age/persona notes, appearance descriptor, avatar asset, accent
palette, voice parameters (pitch/rate), style weights, default difficulty, greeting
and idle line pools, and a vocabulary tier.

- **Tabeen:** 12, loud, dramatic, competitive, loves singaras, blames them when losing.
- **Matthew:** late 30s, calm, analytical, positional, patient teacher.
- **ManyFolds:** creator, elite, confident, direct, tactical + positional.
- **Radit:** 6, energetic, playful, curious, tactical.
- **Ira:** 3, tiny vocabulary, strongest coach, correct advice always.

### Dialogue correctness model

Coaches do **not** free-generate chess claims (no remote LLM, no hallucination). The
analysis layer emits typed events:

```kotlin
sealed interface DialogueEvent {
  data class Blunder(val san: String, val bestSan: String, val cpLoss: Int,
                     val motif: Motif?, val phase: Phase) : DialogueEvent
  data class MissedMate(val playedSan: String, val mateIn: Int,
                        val bestSan: String) : DialogueEvent
  data class ForkCreated(val byPiece: PieceType, val attacked: List<PieceType>) : ...
  data class PuzzleSolved(val attempts: Int, val rating: Int) : ...
  data class BattleMove(val san: String, val evalCp: Int, val moveNumber: Int) : ...
  // ...
}
```

The `DialogueComposer` selects templates keyed by `(coach, event, severity)` and binds
only facts present in the event. Variants are chosen deterministically from a seeded
pool for replay consistency. Template tests assert factual invariants, e.g.:

- "free rook" is allowed only when `ForkCreated.attacked` contains a rook and the
  engine line wins it.
- "mate" is allowed only when the score is an actual mate score.
- "best move" is allowed only when `san == bestSan`.
- Ira's output must use only whitelisted vocabulary and simple sentence patterns,
  while still naming the correct piece/action.

If no template is safe, fall back to a neutral, factual line. Personality never
overrides correctness.

### Implemented in Phase 4.5

`CoachEvent` (typed, board-verified) and `MoveExplanation` (what the move does) feed
`DialogueComposer`. `GameEventDetector` derives the event with pure move generation; a
missed mate-in-one is an exact search, not a heuristic.

For verdicts, `MoveReview.classify` consumes two real engine evaluations of the move's
before/after positions and turns the centipawn loss into best/good/inaccuracy/mistake/
blunder, from the student's point of view. `GameViewModel` schedules this review only for
the student's moves on the shared Stockfish instance; it queues behind the opponent's
search and normally completes during the opponent's thinking pause. `UciEngine.configure`
resets `Skill Level` to 20 for full-strength evaluations, so a weak opponent search can
never weaken the coach. The coach strip has a fixed height (it never resizes the board),
is colour-coded by verdict, and taps open the full text.

Board facts come from `Board.pieceAttacks(from, target)`, an exact per-piece attack query
that respects blockers; "the knight attacks the bishop" is therefore a verified claim.
Forks and pins are exact geometric checks, sacrifices mean a minor piece or better is
genuinely attacked and undefended, and opening deviations come from a shallow curated
book rather than a guess. The post-game summary counts only reviews that actually ran.

### Playing style

`CoachStyle` gives each coach aggression / positional / tactical weights and a
centipawn-loss budget. `StyleSelector` scores every MultiPV candidate from board facts
(capture value, check, king pressure, development, centre, castling, forks) and samples
with the difficulty ladder's own weights. ManyFolds and Ira always take the engine's best
move. For weak levels the selector is capped by the ladder's `cpWindow`; at limited
strength it is capped by the coach's `cpBudget`. Style can therefore reorder playable
moves but never increase strength or pick an unsound move.

### Voice

`CoachVoice` interface:

```kotlin
interface CoachVoice {
  val status: StateFlow<VoiceStatus>
  fun speak(coach: CoachId, text: String, rateMultiplier: Float,
            volume: Float, interrupt: Boolean = true)
  fun stop()
  fun shutdown()
}
```

`VoiceStatus` is `Initializing`, `Ready(engine, voice)`, `NoOfflineVoice(detail)` or
`Unavailable(detail)`, so the UI can explain exactly why speech is silent.

`AndroidTtsVoice` uses `android.speech.tts.TextToSpeech`. On init it checks English
language support and selects only voices with `isNetworkConnectionRequired == false`,
highest quality first. If none exists it reports `NoOfflineVoice` and stays silent
rather than falling back to a network voice. Speech uses per-coach pitch/rate combined
with the user's global speed, a per-utterance volume, `QUEUE_FLUSH` for new lines (so a
newer verdict is never buried), and a transient `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`
request so music dips while the coach speaks; focus is abandoned on completion.

`AppContainer` owns one app-scoped voice. `GMasterApp` stops playback on `ON_STOP`, so a
backgrounded app never keeps talking, while configuration changes do not restart the
engine. `GameScreen` speaks each new coach line once and offers an explicit repeat
button; Settings offers enable, volume, speed and per-coach previews. `SilentVoice` is
the no-op fallback.

**Bundled engine decision:** no eSpeak NG (or similar) is shipped. It would add tens of
megabytes and a second synthesis stack, while the platform already exposes embedded
voices (verified with Google TTS `*-embedded`/`*-local` voices in airplane mode). The
trade-off is explicit: devices with no offline English voice data get a clear message
and text-only coaching instead of a silently failing or networked voice.

## 7. Persistence

### DataStore (preferences)

Keys: theme, tablet mode, default coach, default timer, board palette, piece set,
voice enabled/volume/speed, last assessment completion, onboarding version, sound,
haptics, analysis budget. DataStore is the source for UI settings; Room stores records.

### Room schema (current: v3)

Only the tables below exist today; the wider list is the planned target.

| Table | Key columns | Purpose |
| --- | --- | --- |
| `player_profile` | id, displayName, createdAt, estimatedElo, assessmentCompleted, avatarCoachId | Local player |
| `assessment_session` | id, startedAt, completedAt, puzzleScore, gameScore, estimatedElo, detailJson | Assessment audit |
| `game_record` | id, playedAt, mode, coachId, coachElo, playerColor, result, termination, pgn, timeControl, durationMs, analysisState | Match history |
| `assessment_record` | id, completedAt, estimateElo, lowElo, highElo, puzzleCorrect, puzzleTotal, gameScoreTenths, durationMs, mode | Assessment audit |
| `game_move` | id, gameId, ply, san, uci, fenAfter, clockMs, evalCp, mateIn, classification, bestUci, cpLoss | Per-move analysis |
| `game_analysis` | id, gameId, engineName, depth, accuracyWhite, accuracyBlack, summaryJson | Analysis result |
| `puzzle` | id, fen, moves, rating, category, themes, san, setupSan, solver | Verified puzzle catalogue (seeded from asset) |
| `puzzle_attempt` | id, puzzleId, category, puzzleRating, attemptedAt, solved, hintsUsed, elapsedMs, ratingAfter | Every puzzle attempt and rating change |
| `puzzle_progress` | puzzleId, dueAt, intervalIndex, attempts, lapses, lastSolved, lastAttemptAt | Spaced-repetition queue |
| `course` | id, title, level, orderIndex | Curriculum |
| `lesson` | id, courseId, title, orderIndex, contentJson | Lesson content |
| `lesson_progress` | lessonId, status, score, completedAt | Learning progress |
| `weakness_stat` | tag, count, lastSeenAt, severity, source | Adaptive training |
| `training_plan` | id, createdAt, targetElo, planJson, active | Personalized plan |
| `coach_battle` | id, whiteCoach, blackCoach, elo, result, pgn, createdAt | Battles |
| `engine_log` | id, createdAt, engineVersion, command, summary | Debug/audit (bounded) |

Indices on foreign keys, `(playedAt)`, `(puzzle_attempt.attemptedAt)`,
`(puzzle_attempt.puzzleId)`, `(puzzle_progress.dueAt)` and `(tag)`.
Migrations are explicit and tested; `exportSchema = true`. Schema v3 adds the three
puzzle tables via `MIGRATION_2_3`, verified by `GMasterDatabaseTest`.

Puzzles are loaded from `assets/puzzles/gmaster_puzzles.dat` (gzip CSV). The seed is
idempotent: `PuzzleRepository.ensureSeeded()` compares the stored row count and inserts
the parsed catalogue in one transaction. The in-app 0x88 engine is the runtime authority
for legality; `PuzzleSeedValidationTest` replays the exact packaged asset on the JVM and
`PuzzleSeedTest` repeats it on-device, where Stockfish also confirms one puzzle per
motif. The `.dat` extension is deliberate: APK packaging transparently gunzips `.gz`
assets, which would break the gzip reader.

### Data flow examples

- **Play:** UI → `GameViewModel` → `GameState` (rules) → UI. On player move, AI use case
  → `EngineRepository` → legal move → `GameState`. On game end → persist game →
  enqueue analysis.
- **Analysis:** WorkManager/Coroutine → `GameAnalyzer` → engine MultiPV per ply →
  `MoveClassifier`/`Accuracy`/`MotifDetector` → Room → UI.
- **Training:** `BuildTrainingPlan` reads recent `game_move` classifications, puzzle
  attempts, lesson progress, and `weakness_stat` → plan → Room → Home/Puzzles/Learn.

## 8. Assessment and rating

**Implemented in Phase 6.**

The first launch renders `AssessmentScreen` instead of the navigation scaffold while
`assessment_completed` is false. There is no top bar, no bottom navigation, no back
action (`BackHandler` consumes it), and no process-death shortcut: the flag is written
only after a Room record exists.

`AssessmentViewModel` owns a four-stage machine:

1. **Intro** — explains the process and captures the player name (persisted immediately).
2. **Puzzles** — eight fixed positions in `AssessmentPuzzles`, one move each, rendered on
   the shared `ChessBoard`. A JVM test proves every FEN is legal and that each claimed
   mate/capture/check/promotion is actually present. A wrong legal move or a skip is
   recorded as incorrect; the prompt shows the motif.
3. **Games** — two `ChessGame` instances (400 Elo as White, 800 Elo as Black), capped at
   30 plies or 60 s. Opponent moves come from the real `EngineRepository` and are
   re-validated with `UciProtocol.toMove`. Resign is allowed; an engine failure offers a
   puzzles-only path so the assessment never dead-ends.
4. **Summary** — estimate, range, tactics count, game points, duration, and buttons to
   Home or the profile.

The estimator (`domain/assessment`) is deterministic:

- `puzzleEstimate` maps weighted correctness onto 400..2000 (65% of the blend).
- `gameEstimate` starts at 800 and applies K=400 Elo updates per short game (35%).
- `estimate` clamps to 100..2700 and always emits `low = elo - 150`, `high = elo + 150`
  clipped to bounds. The UI labels it "practice estimate, not a FIDE rating".

Persistence is ordered deliberately: `assessmentDao.insert(record)` first, then
`settingsRepository.completeAssessment(...)`. A crash between them repeats the
assessment instead of skipping it without evidence. `assessment_record` stores the
breakdown (puzzles, game tenths, duration, INITIAL/REASSESS). `ProfileViewModel` combines
DataStore settings with the Room history; Settings can mark the assessment pending again,
which opens a fresh ViewModel instance and keeps prior records.

## 9. Analysis and post-game interrogation

- Analyze every ply with MultiPV 3 at a budget appropriate to the device.
- `cpLoss = max(0, evalBeforeBest - evalAfterPlayed)` in side-to-move perspective,
  with mate scores mapped to large finite values.
- Accuracy uses the win-probability loss method:

```
win% = 50 + 50 * (2 / (1 + exp(-0.00368208 * cp)) - 1)
moveAccuracy = clamp(103.1668 * exp(-0.04354 * (winBefore - winAfter)) - 3.1669, 0, 100)
```

  (This is the widely used Lichess-style formula; it is an estimate, not a truth.)
- Classification: best (0–10 cp), good (10–50), inaccuracy (50–100), mistake
  (100–250), blunder (>250), missed mate (mate available, not played), missed win
  (winning eval thrown away).
- **Critical positions:** largest cp swings; stored for replay.
- **Motifs:** detected by the rules engine on the position (fork/pin/skewer/discovered
  attack/removing defender) and cross-checked with engine lines.
- **Opening:** local ECO/opening book matching; no network.
- **Coach explanation:** one factual event bundle per critical position; each coach's
  composer phrases it. Interactive replay lets the user try alternatives, which are
  validated and evaluated live.

No accuracy is shown until analysis completes. Partial results are labeled.

## 10. Puzzles

- Source: Lichess puzzle database (CC0) as the initial verified corpus, filtered by
  rating/motif and validated locally. Attribution in `THIRD_PARTY_NOTICES.md`.
- Import pipeline (build-time script + in-app asset): parse CSV → validate FEN →
  replay solution UCI → require legal, non-trivial continuation → validate with
  Stockfish → deduplicate → write compressed asset.
- Every puzzle ships with: id, FEN, solution (UCI + SAN), side to move, rating, themes,
  objective, hints, explanation. Categories map to the requested list.
- Runtime: first move is the opponent's setup move from the source data; the user must
  find the winning continuation. Alternative mating moves may be accepted only when
  they are also wins, verified by engine eval; this is documented per puzzle.
- Progress: attempts, solved, hints, time; spaced repetition (1d/3d/7d/21d) and
  difficulty adaptation; coach rotation across puzzles.
- Offline updates: import a signed/validated pack via SAF; no network required.

## 11. Learn

- Four courses × lessons, content as versioned JSON with FEN demos and expected moves.
- Lesson player: board + explanation + "show me" + "your turn" exercises. Wrong moves
  are explained from actual position facts, not generic text.
- Completion and quiz scores in Room; prerequisites gate advanced courses.
- Coaches narrate lesson text in their voice/personality; chess facts come from the
  lesson's verified content and engine checks.

## 12. Themes

`GMasterTheme` is a sealed token set applied through `CompositionLocal`s:

- colors (surface, container, accent, board light/dark, highlight, check, coordinate)
- typography (font family, scale, weights)
- shapes (corner radii per component class)
- elevation/borders/glass
- motion (durations/easings for screen, dialog, piece)
- board palette and piece set
- background renderer (flat / gradient / blur / texture)
- component overrides (top bar, nav, cards, dialogs, buttons)

Themes:

1. **Chess.com-inspired Default:** clean flat surfaces, green/cream board, compact
   controls, minimal chrome, no branding/assets.
2. **Material 3 Expressive:** dynamic color (API 31+ with fallback), large expressive
   type, rounded containers, spring motion.
3. **Android 4 / Holo:** square corners, light-grey/dark-grey palette, Roboto, Holo
   blue accents, old-style list menus, fade/slide animations.
4. **Windows 7 Aero:** translucent glass panels, gradient borders, window open/close
   scale/fade, blur behind panels where supported; a "reduce effects" fallback for
   low-end devices and API < 31.

Persist theme in DataStore and apply before first frame (splash/theme pre-load) to avoid
a flash. Screenshot tests cover all four at phone and tablet widths.

**Implemented now (Phase 3, earlier than planned):** `ThemeVisuals` holds a complete
Material 3 `ColorScheme`, `GMasterColors` board palette, `Shapes`, `Typography`, plus a
`ThemeStyle` enum for structural branching and per-theme chrome (top-bar/bottom-bar
colors and brushes, background brush, card tints and border color). `GMasterTheme`
paints the root background and applies the selected set to the whole app; `GmTopBar`,
the bottom nav/rail and `GmSectionCard`/`QuickActionCard` branch on `ThemeStyle` so each
theme has its own chrome and card shape. The saved theme is loaded before the first real
frame to avoid a default-theme flash. Screens read semantic Material roles; only the
chess board reads `LocalGMasterColors` for its palette.
What remains for Phase 12 is per-theme motion, real Aero glass/blur with a fallback,
per-theme piece sets, live previews and tablet-width screenshot coverage.

## 13. Navigation, tablet mode, lifecycle

- Single activity, Compose `NavHost` with seven top-level destinations: Home, Play,
  Puzzles, Learn, Coach Battles, Progress, Settings. A separate `game` route hosts the
  board; top and bottom bars collapse to give the board maximum space, with a back arrow.
- First-launch gate is a separate graph; it cannot be popped until complete.
- Adaptive shell: bottom navigation on compact width; navigation rail + two-pane
  content on medium/expanded width **only when Tablet Mode is enabled and the device
  is in landscape**. Setting default OFF; phone portrait always uses the standard
  layout. The Game screen uses a board + side panel split in wide landscape.
- Play/Puzzles/Learn/Battles screens use a shared `BoardPane` + `SidePanel` scaffold so
  tablet mode rearranges, not rewrites, screens.
- The Phase 2 clock is driven by `SystemClock.elapsedRealtime()` inside `GameViewModel`,
  so rotation and temporary backgrounding do not lose time. Process-death restoration
  is a documented Phase 2 follow-up (TODO).
- `ViewModel` owns UI state; repositories own data; no Android types in core chess.

## 14. Performance and battery

- Engine: 1 thread (2 max), 16–64 MB hash, bounded nodes/depth; stop on background.
- Post-game analysis uses WorkManager with battery-not-low constraints and a foreground
  notification for long jobs; resumable.
- Compose: immutable state, stable keys, `derivedStateOf`, avoid per-frame allocations;
  board drawn with a single `Canvas`/draw layer for pieces and highlights.
- DB: indexed queries, paging for long history, transactions for imports.
- Assets: compressed puzzle DB, downscaled avatars, vector pieces; measure APK size.
- Aero blur only when supported and enabled; otherwise gradients/shadows.

## 15. Testing strategy

| Level | Coverage |
| --- | --- |
| Unit (JVM) | perft, FEN/SAN/PGN round-trip, repetition/50-move/insufficient material, clocks, Elo/accuracy math, move classification, dialogue fact invariants, style selection bounds, theme token completeness |
| Engine integration | UCI handshake, option setting, MultiPV parsing, mate scores, stop/cancel, crash restart (x86_64 emulator) |
| Room | schema, migrations, DAO queries, seed idempotency |
| Compose UI | board tap/drag, promotion picker, navigation gate, settings persistence, theme switch, tablet layout |
| End-to-end | fresh install → assessment → game → analysis → training → restart |
| Visual | visible emulator, screenshots, logcat inspection, rotation/process death |

Commands will be documented in Phase 1 (`./gradlew test`, `connectedAndroidTest`,
`scripts/install-debug.sh`).

## 16. Testing environment: Waydroid and the emulator

- Waydroid 1.6.3 is installed and binderfs works (`/dev/binderfs/anbox-binder` present),
  but `waydroid init` did not finish: the 847 MB system image download from SourceForge
  ran at ~10–30 KB/s. No images exist, so Waydroid cannot boot yet.
- Visible testing therefore uses the installed **Android Emulator** (`android-35
  google_apis x86_64`, KVM) with host GPU (`-gpu host`, Mesa Intel HD 4400) at
  720×1280. `adb` handles install, input, screenshots and logcat.
- If the Waydroid images are fetched later, the project can switch runtimes; no app
  architecture depends on the test host.

## 17. Licensing and compliance

- **GMaster:** GPL-3.0-or-later (compatible with bundled Stockfish).
- **Stockfish:** GPL-3.0-or-later; pin source/commit, ship build scripts, include
  license and corresponding-source offer. Do not ship a binary without source access.
- **Puzzles:** Lichess puzzle DB is CC0; retain attribution and source metadata.
- **Pieces/art:** choose an original or GPL-compatible set (Merida GPLv3 or original
  vectors). If using CC BY-SA assets, verify GPL compatibility before shipping;
  otherwise do not bundle. No Chess.com assets or trademarks.
- **Fonts/icons:** system fonts or Apache/OFL fonts with notices; Material icons under
  Apache 2.0.
- `THIRD_PARTY_NOTICES.md`, `LICENSE`, `CONTRIBUTING.md` created by Phase 15 (scaffold
  in Phase 1).

## 18. Known limitations and open decisions

1. **Waydroid:** cannot run on the current kernel without system changes (see §16).
2. **Sub-1320 Elo:** Stockfish's Elo limiter does not go below ~1320; the ladder is a
   controlled approximation and will be calibrated, not claimed exact.
3. **Offline TTS:** Android TTS voice data availability varies by device. Guaranteed
   offline speech may require bundling an engine (size/licensing trade-off) — decide in
   Phase 5 with measurements.
4. **Stockfish binary size / NNUE:** the full network is large; a compact net and
   per-ABI packaging will be measured. Strength/size trade-off documented.
5. **Puzzle corpus size:** the full Lichess DB is large; ship a filtered seed and a
   validated optional pack, not an unbounded database.
6. **True 2700 strength on a phone:** depth/node caps on low-end hardware may not reach
   full 2700 in practice; the label is the configured target, and measured results will
   be published.
7. **Assessment accuracy:** a short assessment yields a range, not a precise rating.
8. **Aero blur:** GPU cost on low-end devices; fallback required.

## 19. Architecture decision records (initial)

- **ADR-001:** Single `:app` module with package boundaries, manual DI. Rationale:
  fastest reliable build on the installed toolchain; easy to split later. Revisit if
  build times exceed ~2 minutes.
- **ADR-002:** 0x88 mailbox rules engine in pure Kotlin. Rationale: correctness and
  auditability; sufficient speed. Stockfish handles heavy search.
- **ADR-003:** Stockfish as an external process via extracted native binary, not JNI.
  Rationale: crash isolation, simple UCI, easier upgrades; requires extractNativeLibs.
- **ADR-004:** Template-based, fact-bound dialogue instead of an on-device LLM.
  Rationale: offline, deterministic, no hallucinated chess advice; small APK.
- **ADR-005:** GPL-3.0-or-later for the whole app. Rationale: clean Stockfish
  distribution compliance.
- **ADR-006:** DataStore for settings, Room for records. Rationale: appropriate
  transactional/query needs; avoids overloading one store.
- **ADR-007:** Visible Android Emulator for testing while Waydroid is blocked by kernel
  binder support. Rationale: honors visible testing without risky system changes.

## 20. Phase 2 implementation status

1. `domain/chess/ChessTypes.kt`, `Board.kt` — 0x88 rules, move generation, perft.
2. `domain/chess/Notation.kt` — SAN, PGN writer/reader, UCI.
3. `domain/game/ChessClock.kt`, `ChessGame.kt` — clocks, history, status, PGN, undo.
4. `ui/components/ChessBoard.kt` — Canvas board, tap/drag, highlights, animation.
5. `ui/screens/GameScreen.kt`, `ui/viewmodel/GameViewModel.kt` — playable screen and
   persistence of finished games.
6. `ui/screens/PlayScreen.kt` — setup, start button, honest local-play explanation.
7. Tests — perft, SAN/PGN/UCI, clock, game flow, ViewModel taps, Compose board taps.
8. Visible emulator verification and screenshots (see `artifacts/screenshots/`).

## 21. Phase 3 implementation notes

- `engine/Stockfish-sf_19` is the pinned source; `engine/build-stockfish.sh` reproduces
  the NDK 27 build with `EXTRACXXFLAGS="-DNNUE_EMBEDDING_OFF"`.
- Binaries ship as `jniLibs/<abi>/libstockfish.so` with `useLegacyPackaging = true` and
  `android:extractNativeLibs="true"`; this avoids Android 10+ exec restrictions on the
  writable data directory.
- `StockfishInstaller` copies the binary and `nn-1a298aa575a0.nnue` into
  `filesDir/engine`, sets the executable bit and passes the net path with `EvalFile`.
- `UciEngine` owns the process, a reader coroutine, request IDs, a watchdog, `stop`
  cancellation and restart-after-crash. Searches never run on the main thread.
- The opponent path asks for MultiPV candidates, applies the provisional ladder, and
  re-validates the chosen UCI move against the app's 0x88 rules before playing it.
- Engine self-play is a test-only harness under `androidTest`; it is not user-facing and
  does not publish ratings.
