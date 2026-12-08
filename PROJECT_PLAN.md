# GMaster — Project Plan

Status: **Phase 7 complete — Phase 8 next (awaiting acceptance)**
Last updated: 2026-12-08

## 1. Mission

Build a genuinely useful, offline-first Android chess training platform that takes a
beginner (including a 100-Elo player) through a structured path toward competitive
chess. Improvement must be measurable and honest: every evaluation, accuracy figure,
puzzle solution, and recommendation is grounded in real chess rules and real engine
calculation.

### Non-goals

- No guarantee of "Grandmaster in two months" or any fixed rating gain.
- No cloud accounts, online multiplayer, remote analysis APIs, or telemetry.
- No fabricated engine evaluations, accuracy numbers, or "AI" chess advice.
- No copyrighted Chess.com branding or assets.
- No placeholder screens presented as finished features.

### Definition of done (project level)

1. A release APK installs and runs on a clean Android 7.0+ device and the emulator.
2. Every advertised feature works offline and is reachable from the UI.
3. Chess rules pass a perft test suite; engine analysis comes from Stockfish.
4. The first-launch assessment cannot be skipped and never repeats unless requested.
5. Progress, settings, and history survive process death and device restart.
6. No known crash or data-loss bug in normal flows.
7. Source, build instructions, licenses, and Stockfish source are complete.

## 2. Environment facts that shape the plan

- Build with the installed **JDK 17** (`/home/rayyan/AITOOLS/android/jdk`); the default
  JDK 25 is newer than the selected AGP/Gradle combination and is not used for builds.
- Gradle 8.13 is cached; Android SDK 35, build-tools 35.0.0, and NDK 27 are installed.
- The Android emulator (x86_64, API 35) is installed and KVM works. A 720×1280 AVD
  (`GMaster_API_35`) runs with host GPU acceleration and is the visible test device.
- **Waydroid** is installed and binderfs works (`/dev/binderfs/anbox-binder`), but its
  `init` did not complete: the 847 MB system image download from SourceForge ran at
  roughly 10–30 KB/s. Until images exist, Waydroid cannot boot; no kernel change is
  needed. The emulator remains the working visible target.
- The machine has 4 cores, 7.6 GiB RAM, and 197 GiB free. Memory pressure is real:
  stop Gradle daemons and use host GPU rendering for the emulator. Engine analysis must
  be bounded (threads = 1–2, depth/node budgets) to keep the UI responsive.

## 3. Phase roadmap

Each phase ends with a build (where code exists), tests, documentation updates, an
honest bug list, and a full stop for approval. Phases may be reordered only with a
written reason in `DEVELOPMENT_LOG.md`.

### Phase 0 — Inspection and architecture (COMPLETE)

**Objectives:** Inspect the machine and toolchain; choose a compatible stack; design
the architecture; identify risks; record everything.

**Deliverables:** `README.md`, `PROJECT_PLAN.md`, `ARCHITECTURE.md`,
`DEVELOPMENT_LOG.md`, `TODO.md`, `docs/ENVIRONMENT.md`.

**Acceptance:** No files outside the project are modified; no installs performed;
Waydroid limitation documented; stack versions pinned to installed/cached tools.

---

### Phase 1 — Android bootstrap, navigation, settings foundation, first APK (COMPLETE)

**Objectives:** Create a buildable Compose app with the final package layout, theme
token system, navigation shell, DataStore settings, Room skeleton, and CI-friendly
build. Produce and install the first debug APK.

**Deliverables:**

- Gradle wrapper 8.13, version catalog, JDK 17 pin, `local.properties`.
- `:app` module with Kotlin 2.0.21, Compose BOM 2024.12.01, Material 3.
- Navigation: Home, Play, Puzzles, Learn, Coach Battles, Progress, Settings.
- Chess.com-inspired default theme tokens (real theme switching later).
- DataStore settings: theme, tablet mode, default coach, default timer, voice prefs.
- Room database skeleton + first migration/test harness.
- App icon, splash, base typography, empty-state components (no dead buttons).
- First debug APK installed and launched in a **visible** emulator.

**Acceptance:** App launches; all seven destinations are reachable; settings persist
across restart; no crashes in logcat; APK builds from clean with documented command.

**Phase 1 result (2026-12-05):** met. APK built and installed on the visible emulator;
seven destinations verified; DataStore persisted across force-stop/relaunch; tablet
rail, rotation, and both destructive dialogs verified; JVM and Room instrumented tests
pass; no app crashes in logcat. See `DEVELOPMENT_LOG.md` for the bug list.

---

### Phase 2 — Chess core, board UI, clocks (COMPLETE)

**Objectives:** Implement complete, tested chess rules and a polished playable board.

**Deliverables:**

- Pure-Kotlin chess core: board representation, FEN, SAN/UCI, legal move generation,
  castling, en passant, promotion, check/checkmate/stalemate, repetition, fifty-move,
  insufficient material, PGN import/export.
- Perft suite (start position, Kiwipete, position 3/4/5 at depths that run in CI).
- Compose board: drag-and-drop and tap-to-move, legal-move dots, last-move and check
  highlights, flip, coordinates, promotion picker, animated moves, move list.
- Clocks: 1/10/30/60 min and unlimited; correct increment-free handling, pause/resume,
  lifecycle-safe state; flag detection.
- Undo in casual modes only, with documented rules.

**Acceptance:** Perft numbers match reference values; all special moves can be played;
clocks survive rotation/backgrounding; instrumented board tests pass.

**Phase 2 result (2026-12-05):** met. The 0x88 engine passes the standard perft suite
(start depth 4, Kiwipete depth 3, positions 3/4/5/6 depth 3–4) plus SAN/PGN/UCI,
make/unmake and special-move tests. The board supports tap and drag, promotion, animation,
flip, undo, move list, captured material and result dialogs. Clocks use monotonic time and
survive rotation through the ViewModel; finished games are saved to Room with PGN. The
board is intentionally local two-player until Phase 3. See `DEVELOPMENT_LOG.md`.

---

### Phase 3 — Stockfish integration, analysis, opponent AI, difficulty ✅ complete

**Status (2026-12-06):** Implemented and verified on the x86_64 emulator. Stockfish 19 is
built from pinned source with NDK 27 for `arm64-v8a` and `x86_64`, bundled with NNUE and
the GPL source offer. Real-engine tests pass (handshake, evaluation, mate-in-one, legal
moves at 100 and 2700, bounded answer time). A 6-game self-play sample at 60 plies scored
5–1 for 2700 over 100 — directionally correct but too small to calibrate; Phase 14 does
the real measurement.

**Objectives:** Real engine in the app, running off the main thread, with calibrated
playing strength 100–2700.

**Deliverables:**

- Build Stockfish from pinned source with NDK 27 for `arm64-v8a` + `x86_64`
  (and `armeabi-v7a` if practical); bundle binary + NNUE file + GPL source offer.
- UCI process client: start/stop, options, position, go, MultiPV parsing, cancellation,
  crash recovery, wake-lock policy, battery-aware limits.
- Engine repository exposing evaluation, best move, PVs, mate scores.
- Opponent AI and difficulty map. UCI_LimitStrength/UCI_Elo for ≥1320; Skill Level +
  depth/node caps + bounded MultiPV selection below that. No purely random blunders.
- Provisional difficulty table and a self-play calibration harness (final calibration
  in Phase 14).
- Engine integration tests on x86_64 emulator.

**Acceptance:** Engine answers within budget; mate detection correct; analysis does
not block UI; difficulty 100 is clearly weaker than 2700 over a test match set;
license/source compliance in place.

---

### Phase 4 — Five coaches, personalities, dialogue, styles

**Status (2026-12-07): complete.** The dialogue half shipped as Phase 4.5; the playing
half and the remaining event types shipped as Phase 4.75 and close Phase 4.

**Objectives:** Make coaches feel distinct while keeping every chess claim correct.

**Deliverables:**

- Sealed coach profiles: Tabeen, Matthew, ManyFolds, Radit, Ira. Bio, avatar, palette,
  voice parameters, difficulty defaults, playing-style weights.
- Structured event system (`Blunder`, `Brilliant`, `MissedMate`, `Fork`, `Pin`,
  `OpeningDeviation`, `EndgameError`, `PuzzleSolved`, `BattleMove`, ...).
- Dialogue composer: engine-derived facts + personality templates; variable binding
  for actual moves/pieces/evaluations. Ira uses a tiny vocabulary but the same facts.
- Style-biased move selection among engine-approved candidates, bounded by a
  centipawn-loss budget appropriate to difficulty.
- Coach picker, coach profile screens, in-game commentary, pre-game and post-game lines.
- Tests asserting statements match facts (e.g., "free rook" only when a rook is
  actually capturable with a winning line; "mate" only on a real mate score).

**Acceptance:** All five selectable at all difficulties; styles differ measurably in
move choice; no factually false advice in the dialogue test matrix.

**Delivered in Phase 4.75 (2026-12-07):**

- `CoachStyle` + `StyleSelector`: every non-precision coach scores each engine-approved
  candidate on board facts (captures/checks/king pressure, development/centre/castling,
  forcing/forking play) and samples within a centipawn-loss budget. ManyFolds and Ira
  always play the engine's best move; Tabeen, Matthew and Radit diverge measurably.
  Weak levels keep the difficulty ladder's own candidate window, so style can never
  secretly play above the chosen rating.
- Brilliant verdict: the engine's best move while deliberately leaving a minor piece or
  better hanging. Bad sacrifices remain blunders.
- Facts extended: forks, pins, sacrifices, opening-book deviations, and endgame labels
  for late mistakes.
- Curated `OpeningBook` (shallow mainlines) so "leaves the book" is never guessed.
- Post-game summary with reviewed-move counts and an auditable accuracy figure.
- Tests: style budgets and measurable divergence, opening-book boundaries, brilliant vs
  bad sacrifices, accuracy, endgame wording, and summary counts.

---

### Phase 4.5 — Coach profiles and factual dialogue (first half of Phase 4)

**Status (2026-12-06): complete.** A deliberately scoped, shippable half of Phase 4.
The remaining half is complete above as Phase 4.75.

**Delivered:**

- Full `CoachProfile` for Tabeen, Matthew, ManyFolds, Radit and Ira: bio, style summary,
  default strength, voice pitch/rate, alongside the existing accent/tagline/initial.
- Read-only coach profile dialog opened from an info button on each coach card on the
  Play screen.
- Structured, board-verified `CoachEvent` system for the exact subset: game start,
  ordinary moves, captures, promotions, checks, missed mate-in-one, checkmate,
  stalemate, draws, resignation and timeout.
- `GameEventDetector`: derives the latest event from the move history with pure move
  generation (missed mate-in-one is an exact search, not a heuristic).
- `DialogueComposer`: per-coach voice with variable binding to the real move, piece and
  result; Ira keeps to a ≤4-word vocabulary but the same facts.
- In-game coach strip on the Game screen (portrait and wide) showing the coach's latest
  line, including pre-game and post-game lines. Cached by history+status so it does not
  flicker while the clock ticks.
- **Explanation, not narration:** `MoveExplanation` derives what the move actually does
  from the two positions (develops, takes/controls the centre, attacks a named piece,
  castles, captures, checks, promotes) using a new exact `Board.pieceAttacks` query.
- **Mistake detection with the real engine:** `MoveReview.classify` compares full-strength
  evaluations of the position before and after the student's move, converts the
  centipawn loss into best/good/inaccuracy/mistake/blunder from the student's point of
  view, and quotes the engine's better move and the evaluation change. Reviews run on the
  shared Stockfish instance, queue behind the opponent's search, and normally finish
  during the opponent's thinking pause. A weak opponent's `Skill Level` is reset before
  analysis.
- The coach strip is colour-coded by verdict and taps open the full text so a long
  explanation never steals board space.
- Fact-correctness tests: capture lines name the captured piece, mate is mentioned only
  when mate occurred/missed, quiet lines never claim mate or check, Ira stays terse, and
  coaches sound different.

**Delivered by Phase 4.75:** fork/pin/opening-deviation/endgame events, style-biased move
selection within a centipawn-loss budget, brilliant moves and the post-game summary.
Voice output remains Phase 5.

**Acceptance:** All five coaches selectable at all difficulties; commentary never states
a fact the board does not support (enforced by tests); profiles and dialogue visible in
the app.

---

### Phase 5 — Offline voice

**Status (2026-12-07): complete.**

**Objectives:** Distinct, local speech for all coaches, with graceful fallback.

**Deliverables:**

- `CoachVoice` abstraction over Android TextToSpeech plus a `SilentVoice` fallback.
- Per-coach voice profile (pitch/rate/volume/utterance style), voice-engine discovery,
  offline-voice detection, language checks.
- Settings: enable, volume, speed, per-coach preview and repeat line.
- Lifecycle-safe speaking, queueing, ducking/pausing, speaking during battles.
- Evaluation of a bundled offline engine (eSpeak NG or similar) if the device has no
  usable offline TTS data; decision recorded with size/quality trade-offs.

**Acceptance:** Voice works with airplane mode on the test device if an offline voice is
installed; otherwise the app clearly states why and stays fully usable. No network use.

**Delivered:**

- `CoachVoice` abstraction with `VoiceStatus` (`Initializing`, `Ready`,
  `NoOfflineVoice`, `Unavailable`) and a `SilentVoice` fallback.
- `AndroidTtsVoice`: platform TextToSpeech, English/language checks, local-only voice
  discovery, per-coach pitch/rate combined with a global speed multiplier, per-utterance
  volume, `QUEUE_FLUSH` so new verdicts are not buried, transient audio focus with ducking
  and abandon-on-completion, and lifecycle-safe stop on app background.
- Settings: enable switch, volume and speed sliders, engine status line, and a spoken
  preview for each coach. Corrupt or missing voice data produces an explicit banner.
- Game screen speaks each new explanation/verdict once and offers a repeat button; the
  coach dialog also has a Repeat action.
- **Bundled-engine decision:** not shipped. eSpeak NG would add tens of megabytes and a
  second synthesis stack; embedded device voices already work offline. Devices without
  one get the clear fallback instead of a network voice.
- Verification: Google TTS embedded en-AU/en-US voices synthesised in airplane mode;
  audio focus requested and abandoned per utterance; settings persisted across a cold
  restart; `en-AU`/`en-US` embedded dispatch confirmed in logcat.
- Tests: `CoachVoiceTest` covers settings combination, clamping, distinct audible coach
  profiles and the silent fallback (113 JVM tests total).

---

### Phase 6 — First-launch assessment, player profile

**Status (2026-12-07): complete.**

**Objectives:** Mandatory, non-repeatable, multi-signal strength estimate.

**Deliverables:**

- Onboarding gate that cannot be bypassed (back/gesture handled; state persisted).
- Assessment: ~8 tactical positions across motifs plus 2 short games vs a stepping
  engine; time and correctness captured.
- Estimator combining puzzle performance and game results into a range, clamped and
  presented as "estimated playing strength", never FIDE.
- Player profile screen; reassessment from Settings; history of estimates.
- First-run completion flag in DataStore + Room record; process-death safe.

**Acceptance:** Fresh install always shows assessment; completing it lands on Home;
relaunch does not show it; reassessment works; estimate responds sensibly to strong vs
weak performance (test fixtures).

**Delivered:**

- A full-screen assessment gate with no top bar, no bottom navigation and a swallowed
  back gesture. The completion flag lives in DataStore; the summary is still shown after
  the flag flips, in-session, until the student taps Go to Home.
- Eight built-in tactical positions covering back-rank mate, queen mate, knight fork,
  pin, skewer, promotion, removing the attacker and smothered mate. A unit test verifies
  every FEN is legal and that the claimed mate/capture/check/promotion is real.
- Two short games (400 Elo as White, 800 Elo as Black) against the bundled Stockfish
  engine, capped at 30 plies or 60 seconds per game, with resign support and an
  engine-unavailable escape that keeps puzzle data.
- `AssessmentEstimator` blends weighted puzzle correctness (65%) with K=400 game-score
  updates (35%), clamps 100..2700 and always returns a low–high range. It never calls the
  result a FIDE rating.
- Room table `assessment_record` (version 2, migration 1→2) stores the estimate, range,
  tactics score, game points and mode; DataStore stores the completion flag plus the
  latest estimate. Room is written before the flag, so a crash can only repeat the
  assessment, never skip it without evidence.
- Player profile screen with current estimate and full history; Settings exposes the
  name, current estimate, View profile and Reassess. Reassessment opens a fresh session
  while keeping earlier records.
- On-device verification: fresh install gated; 1/8 tactics and two resignations produced
  397 (247–547); back was blocked; relaunch went straight to Home; reassessment produced
  a second history entry.

---

### Phase 7 — Puzzles and puzzle database

**Objectives:** Large, verified, offline tactical training with coaching.

**Deliverables:**

- Verified puzzle import pipeline (planned source: Lichess puzzle DB, CC0), filtered
  by rating and motif; every solution validated by the in-app rules engine and
  Stockfish before packaging.
- Room tables + bundled compressed seed data; categories: mate 1/2/3, fork, pin,
  skewer, discovered attack, deflection, removing the defender, sacrifice, defense,
  endgame, positional, opening trap, advanced calculation, GM-level.
- Puzzle player UI: objective, turn indicator, move validation, hints, explanation,
  rating, retry, coach rotation (all five rotate).
- Progress tracking, streaks, spaced repetition queue, difficulty adaptation.
- Optional update mechanism (file import / future download), still fully offline.

**Acceptance:** No illegal or unsolvable puzzle in the shipped set (validated by test);
solutions accept only correct continuations; hints/explanations are accurate; progress
persists.

---

### Phase 8 — Learn curriculum

**Objectives:** Teach beginner → expert with interactive, offline lessons.

**Deliverables:**

- Four courses (Beginner, Intermediate, Advanced, Expert) mapped to the requested
  topic list; ordered lessons with prerequisites.
- Lesson format: explanation, interactive FEN positions, guided move sequences,
  exercises, knowledge checks, coach-voiced commentary.
- Lesson player reusing board/engine; wrong-answer feedback explains the actual reason.
- Progress tracking, completion states, next-lesson recommendations.
- Content authored as structured data (JSON/Markdown + FEN), versioned and testable.

**Acceptance:** Every lesson opens, every interactive position is legal, checks grade
correctly, progress persists; no lesson depends on network.

---

### Phase 9 — Post-game interrogation and interactive replay

**Objectives:** Real analysis after every game, explained in each coach's voice.

**Deliverables:**

- Background analysis job: MultiPV sweep, centipawn loss per move, classification
  (best/good/inaccuracy/mistake/blunder/missed mate/missed win), opening identification
  (local ECO data), phase detection, accuracy estimate from win-probability loss.
- Report screen: accuracy, counts, critical positions, missed opportunities, better
  alternatives, strategic notes grounded in eval features.
- Interactive replay: step through, try alternatives on the board, see engine lines,
  compare player vs best move.
- Coach explanation dialogue built from real events.
- Bounded analysis presets for low-end devices (depth/nodes/time caps).

**Acceptance:** Analysis is reproducible and matches engine output; accuracy formula is
documented and unit-tested; replay accepts legal alternatives; no fake stats.

---

### Phase 10 — Adaptive training and personalized lessons

**Objectives:** Turn recurring mistakes into a targeted training plan.

**Deliverables:**

- Weakness aggregation across games/puzzles/lessons (fork, pin, opening development,
  mate finishing, endgame technique, blunder rate, time pressure).
- Personalized post-game lesson generator selecting real exercises that target the
  game's actual errors (win or lose).
- Training plan screen: daily queue, recommendations, difficulty adjustment, estimated
  Elo trend.
- Adaptive difficulty based on recent performance; transparent explanations.
- Improvement history charts.

**Acceptance:** Recommendations cite the underlying mistakes; completing targeted
training changes the plan; no invented progress.

---

### Phase 11 — Coach Battles

**Objectives:** Watch any two coaches play, with live, context-aware commentary.

**Deliverables:**

- Matchup setup: coaches, difficulty per side, time control, colors.
- Local auto-play engine with per-coach style and strength; pause/step/speed controls.
- Live commentary from both coaches keyed to actual moves/evaluations; post-game
  summary.
- Battle history stored locally; resume after lifecycle events.
- Fully offline.

**Acceptance:** Battles run to legal completion or draw; commentary matches the board;
history persists; no network.

---

### Phase 12 — Four complete themes

**Status (2026-12-06):** All four themes are selectable, persisted and now match their
supplied reference images structurally, not just by accent color. Each defines its own
chrome, surfaces, background and board: Chess.com dark charcoal shell with green/cream
board; Material 3 Expressive cream canvas with mint/teal/sage/coral tonal cards and very
rounded pill geometry; Android 4/Holo blue `#33B5E5` action bar over black list-style
cards with square corners; Windows 7 Aero blue glass gradient chrome, translucent
window-like cards and a taskbar-style nav bar. Screenshots of each theme on Home, Play,
Game and Settings are in `artifacts/screenshots/`. What remains for Phase 12 is
theme-specific motion, real Aero blur with performance fallbacks, per-theme piece sets
and live previews.

**Objectives:** Four genuinely different visual systems, persisted.

**Deliverables:**

- Theme token architecture: color, typography, shape, elevation, motion, board palette,
  piece set, component overrides, background renderer.
- **Chess.com-inspired Default** (no branding/assets), **Material 3 Expressive**,
  **Android 4/Holo** (square, grey, old menus/animations), **Windows 7 Aero**
  (translucency, glass borders, window open/close animations, performance fallback).
- Theme picker with live previews; persistence; per-theme board/piece appearance.
- Screenshot tests and performance checks for Aero effects on low-end settings.

**Acceptance:** Themes change structure and feel, not just accents; restart preserves
choice; no illegible text or broken components in any theme.

---

### Phase 13 — Tablet mode and responsive layouts

**Objectives:** Optional side-by-side layout without forcing tablet behavior.

**Deliverables:**

- `Tablet Mode` setting, default OFF; when ON and landscape (or large width), show
  board + panels side by side.
- Responsive navigation rail/drawer, multi-pane Play/Puzzles/Learn/Battles.
- Coach commentary panel beside the board; adaptive board sizing.
- Rotation/process-death state retention; phone portrait remains standard.

**Acceptance:** OFF behaves exactly like the phone layout; ON activates only in
landscape/large width; no content clipped at common sizes.

---

### Phase 14 — Performance, offline verification, hardening

**Objectives:** Low-end reliability, battery/RAM discipline, real calibration.

**Deliverables:**

- Baseline profiles: startup, board recomposition, engine memory, DB queries.
- Engine budget tuning (threads 1, hash 16–64 MB, depth/nodes caps, thermal/battery
  awareness); background analysis via WorkManager with constraints.
- Difficulty calibration via scripted self-play and puzzle benchmarks; publish
  measured results and caveats.
- Offline audit: airplane-mode test of every feature; remove accidental network calls.
- Crash/ANR sweep, StrictMode, leak checks, rotation/process-death matrix.
- Fuzz/property tests for FEN/PGN/rules.

**Acceptance:** Cold start acceptable on emulator and low-end profile; no ANR; all
features pass airplane mode; calibration data documented.

---

### Phase 15 — Release, licensing, documentation, final QA

**Objectives:** Ship a compliant, documented release APK.

**Deliverables:**

- Signed release APK (and AAB if useful), versioning, R8 configuration, mapping files.
- GPL-3.0 license, Stockfish source/build compliance, third-party notices, CC0/CC-BY-SA
  attribution, CONTRIBUTING, CHANGELOG.
- Final README, architecture, troubleshooting, screenshots, known limitations.
- Full regression pass on fresh install, upgrade, process death, offline.
- Final report with remaining bugs and honest feature status.

**Acceptance:** Clean install → assessment → play → analysis → training → restart works;
release APK verifies; licenses complete; no unimplemented feature presented as done.

## 4. Cross-cutting requirements

- **Offline-first:** no runtime network dependency. Any future download is optional.
- **Correctness:** engine facts over personality; rules engine is the single source of
  truth for legality.
- **Performance:** no engine work on the main thread; bounded memory; efficient lists.
- **Accessibility:** content descriptions, scalable text, contrast, touch targets.
- **Data safety:** all writes inside app storage; export/import via SAF only.
- **Privacy:** no analytics, no accounts, no ads, no network permission unless a
  documented optional feature truly needs it (prefer none).

## 5. Risks and mitigations

| Risk | Impact | Mitigation |
| --- | --- | --- |
| Waydroid image download is very slow | Required testing path delayed | Use host-GPU emulator visibly; retry Waydroid images from another mirror when available |
| Stockfish cross-build complexity / NNUE size | Engine not shippable | Pin source, build with NDK 27, test x86_64 first, use compact net, document |
| Sub-1320 Elo calibration is approximate | Weak/strong mismatch | Skill+nodes+MultiPV selection, self-play calibration in Phase 14, honest labels |
| TTS offline voice missing on device | No speech | Detect voices, clear fallback, optional bundled engine evaluation in Phase 5 |
| Compose performance on low-end | Jank | Stable keys, derivedStateOf, avoid recomposition, profile in Phase 14 |
| Large puzzle/lesson assets | APK size | Compression, seed subsets, optional packs; measure |
| GPL compliance mistakes | Legal | GPL-3.0 app, ship Stockfish source/build scripts, notices |
| Assessment feels unfair | Bad first impression | Multi-signal estimate with range, reassessment, transparent explanation |
| Four themes become accent swaps | Requirement failure | Token-level structural overrides + distinct components per theme |

## 6. Phase 0 exit criteria

- [x] Project directory created at `/home/rayyan/AITOOLS/GMaster`.
- [x] Toolchain, SDK, NDK, emulator, ADB, storage, and network inspected.
- [x] No packages installed and no files outside the project modified.
- [x] Stack versions chosen against what is installed/cached.
- [x] Architecture, data model, coach system, engine, voice, and testing strategy designed.
- [x] Waydroid binder limitation documented; testing fallback identified.
- [x] Five required documents created and cross-linked.
- [x] No Phase 1 work started.
