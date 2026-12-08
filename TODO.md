# GMaster — TODO

Last updated: 2026-12-08 (Phase 7 complete; Phase 8 next after acceptance)

## Current status

- Phase 0: ✅ complete (inspection, stack selection, architecture, docs).
- Phase 1: ✅ complete (Android bootstrap, seven destinations, DataStore settings,
  Room skeleton, visible APK, bug fixes, automated tests).
- Phase 2: ✅ complete (0x88 engine, perft, board, clocks, PGN, saved results).
- Phase 3: ✅ complete (real Stockfish, evaluation, 16 strengths, engine tests).
- Phase 4: ✅ complete (five coaches, factual explanations, real-engine reviews,
  style-biased play, brilliant/fork/pin/opening/endgame events, post-game summary).
- Phase 5: ✅ complete (offline coach voice, per-coach pitch/rate, volume/speed,
  previews, repeat, audio-focus ducking, explicit no-voice fallback).
- Phase 6: ✅ complete (mandatory assessment gate, verified tactics, two short engine
  games, ranged estimate, Room history, profile, reassessment).
- Phase 7: ✅ complete (240 verified puzzles across 16 motifs, import pipeline with
  Stockfish confirmation, Room v3 + migration, puzzle player with hints/retry/solution,
  coach rotation, rating, streaks, spaced repetition, dashboard, 142 JVM + 13
  instrumented tests).
- Themes: ✅ all four restyle the whole app; Phase 12 motion/glass detail remains.
- APK: `app/build/outputs/apk/debug/app-debug.apk` (debug, built and installed).

## Blockers requiring a decision

1. **Waydroid images**
   - Waydroid is installed and binderfs works, but `waydroid init` could not finish:
     the 847 MB system image download from SourceForge was running at ~10–30 KB/s.
   - Not a blocker for development: the host-GPU Android emulator is the visible target.
     Retry Waydroid only if you want that specific runtime.
2. **Offline TTS quality**
   - Android TTS offline data availability is device-dependent. Measure in Phase 5;
     decide whether to bundle a small offline engine. Do not claim distinct voices
     until verified.

## Phase 1 — Bootstrap ✅ complete

- [x] Create Gradle wrapper 8.13 (offline-capable) and pin JDK 17.
- [x] `settings.gradle.kts`, root `build.gradle.kts`, `gradle/libs.versions.toml`.
- [x] `local.properties` with SDK path; `local.properties` git-ignored.
- [x] App module: Kotlin 2.0.21, Compose BOM 2024.12.01, Material 3, KSP.
- [x] `GMasterApplication`, `MainActivity`, `AppContainer` (manual DI).
- [x] Theme token system + Chess.com-inspired default theme.
- [x] Navigation shell: Home, Play, Puzzles, Learn, Coach Battles, Progress, Settings.
- [x] DataStore settings: theme, tablet mode, default coach, default timer, voice prefs;
      persistence verified across force-stop/relaunch.
- [x] Room database skeleton + schema export + instrumented DAO tests (2 passed).
- [x] App icon, splash, typography, reusable empty states with honest copy.
- [x] Build debug APK.
- [x] Create AVD, launch **visible** with host GPU, install, navigate all seven screens,
      rotate, test tablet rail, open both confirmation dialogs, kill/relaunch, screenshots.
- [x] Fix discovered issues (duplicate titles, clipped rail, naming, wrap, deprecation).
- [x] Update all docs.
- [x] JVM unit tests (4 passed) and Room instrumented tests (2 passed).

## Phase 2 — Chess core and board ✅ complete

- [x] 0x88 position model, Zobrist, FEN, SAN, UCI, PGN export and PGN import.
- [x] Legal move generation: castling, en passant, promotion, check rules.
- [x] Game status: checkmate, stalemate, repetition, fifty-move, insufficient material.
- [x] Perft harness + reference values (start, Kiwipete, positions 3–6).
- [x] Compose board: tap + drag, legal dots, last move, check, flip, coordinates.
- [x] Promotion dialog, animated moves, move list, undo, resign, rematch.
- [x] Clocks: 1/10/30/60/unlimited, rotation-safe through ViewModel, flag detection.
- [x] Finished games persisted to Room with PGN and real game count in Home/Progress.
- [x] Tests: perft, SAN/PGN, clock, game flow, ViewModel taps, board gestures.

### Phase 2 follow-ups (not blockers)

- [ ] Persist an unfinished game across process death (SavedStateHandle/DB snapshot).
- [ ] Add increment/Fischer time controls (the model supports increment internally).
- [ ] Replace Unicode piece glyphs with original vector artwork in a later polish phase.
- [ ] Add a "resume game" entry once process-death persistence exists.

## Phase 3 — Stockfish ✅ complete

- [x] Pin Stockfish `sf_19`; add GPL notice, source archive and build script.
- [x] Cross-compile with NDK 27 for `arm64-v8a` and `x86_64` (armv7 skipped).
- [x] Bundle `nn-1a298aa575a0.nnue`; APK is ~96 MB; binary ~1.4 MB per ABI.
- [x] `StockfishInstaller`: copy executable + net, verify handshake, record version.
- [x] UCI client: options, position, go, MultiPV, cp/mate, stop/cancel, watchdog,
      crash restart, `ucinewgame`.
- [x] Engine repository + budgets; all work off the main thread.
- [x] Difficulty ladder (100–2700); Skill/depth/node/MultiPV below 1320,
      `UCI_LimitStrength`/`UCI_Elo` at and above 1320.
- [x] Engine integration tests on the x86_64 emulator; self-play harness.
- [x] Document provisional calibration and first-use network copy.

### Phase 3 follow-ups (not blockers)

- [ ] Calibrate the ladder properly in Phase 14 (larger sample, time control).
- [ ] Measure battery/thermal behaviour on a physical arm64 device.
- [ ] Consider a smaller net if APK size becomes a distribution problem.

## Themes — current state (Phase 12 early work)

- [x] All four themes selectable and persisted; selection restyles Material colors,
      typography, shapes, board palette, hero and system bars across the whole app.
- [x] Each theme matches its reference structurally: Chess.com dark charcoal chrome,
      Material 3 Expressive pastel collage, Holo blue action bar over black lists,
      Aero blue glass gradients and translucent window cards.
- [x] Per-theme top bar, bottom nav/rail and card treatments; saved theme is applied
      before the first frame (no default-theme flash on launch).
- [x] Board coordinates stay legible in every theme.
- [x] Screenshot coverage at phone width for all four themes (Home, Play, Game,
      Settings) in `artifacts/screenshots/`.
- [ ] Theme-specific motion, real Aero blur and performance fallback.
- [ ] Per-theme piece sets and live previews.
- [ ] Screenshot coverage at tablet widths.

## Phase 4 — coaches: profiles, dialogue, styles (complete)

- [x] Full profiles for all five coaches (bio, style, default strength, voice params).
- [x] Coach profile dialog opened from the Play screen.
- [x] Board-verified events: start, move, capture, promotion, check, missed mate-in-one,
      checkmate, stalemate, draw, resignation and timeout.
- [x] Per-coach dialogue composer with variable binding; Ira stays at ≤4 words.
- [x] In-game coach strip (pre/in/post-game) on the Game screen.
- [x] Explanations say what the move does (develops, centre, attacks, castles) and tap
      opens the full text.
- [x] Real-engine move review: centipawn-loss verdicts (best/good/inaccuracy/mistake/
      blunder) with the engine's better move and evaluation change.
- [x] Fact-correctness tests so commentary cannot invent tactics.
- [x] Brilliant moves, forks, pins, opening deviations and endgame slips.
- [x] Style-biased move selection within a centipawn-loss budget; styles differ
      measurably and precision coaches always play the best line.
- [x] Post-game accuracy summary from the reviewed moves.

## Phase 5 — offline voice (complete)

- [x] `CoachVoice` abstraction and `SilentVoice` fallback.
- [x] Android TextToSpeech with local-only voice discovery, language checks and
      per-coach pitch/rate.
- [x] Settings: enable, volume, speed, status line and per-coach previews.
- [x] In-game speech of new coach lines plus an explicit repeat action.
- [x] Lifecycle-safe stop on background; transient audio focus with ducking.
- [x] Airplane-mode verification using embedded device voices.
- [x] Bundled-engine decision recorded (not shipped; platform voices suffice).
- [ ] More elaborate utterance styling (pauses, emphasis) if it proves worthwhile.

## Phase 6 — first-launch assessment (complete)

- [x] Non-bypassable gate with back/gesture handled and DataStore completion flag.
- [x] Eight verified tactical positions across mate, fork, pin, skewer and promotion.
- [x] Two capped games against the stepping engine, with resign and engine-failure path.
- [x] Ranged estimator combining tactics and game score, clamped 100–2700.
- [x] Room `assessment_record` table with migration; flag written after the record.
- [x] Player profile screen and full estimate history.
- [x] Settings: name, current estimate, View profile, Reassess.
- [x] Instrumented coverage for assessment storage ordering.
- [ ] Adaptive difficulty that uses the estimate to pick the next opponent (Phase 3/14).

## Phase 7 — puzzles and puzzle database ✅ complete

- [x] CC0 Lichess seed importer with python-chess replay and Stockfish confirmation.
- [x] 240 puzzles, 15 per motif, ratings 600–2209; gzip seed and manifest in assets.
- [x] Room v3 (`puzzle`, `puzzle_attempt`, `puzzle_progress`) with tested 2→3 migration.
- [x] Puzzle player: objective, legal-move validation, alternative mates, two hints,
  retry, solution, factual explanation, promotion picker, back handling.
- [x] Dashboard: rating, solved, streak, due reviews, per-motif progress, recommendation.
- [x] Rating, attempt history, streak and Leitner spacing persisted across relaunch.
- [x] Every shipped line re-validated by the 0x88 engine in JVM and device tests.
- [x] Emulator verification and Phase 7 screenshots in `artifacts/screenshots/`.
- [ ] Optional puzzle-pack import/update mechanism (deferred; bundled seed is complete).

## Phase 8–15 — see `PROJECT_PLAN.md`

(Detailed objectives and acceptance criteria are in the phase roadmap.)

## Known limitations to document honestly in the app

- Estimated strength is not an official FIDE rating.
- Coach commentary covers exact board facts (captures, checks, promotions, forks, pins,
  missed mate, opening deviations) plus shallow real-engine reviews; it does not claim
  deep tactical refutations beyond the quoted evaluation and better move.
- Clocks use no increment yet; the time-control list is 1/10/30/60 minutes or unlimited.
- The board renders Unicode chess glyphs from the device font until final artwork lands.
- The bundled puzzle set is a curated 240-puzzle seed, not the full 4M+ Lichess database;
  downloading the full database was rejected here because the 311 MB archive arrived at
  roughly 10 KB/s. The import script can regenerate a larger set when bandwidth allows.
- The 100–2700 labels are provisional; the ladder is not yet calibrated (Phase 14).
- Themes already restyle the whole app, but Aero's glass/blur and theme-specific motion
  are not implemented until Phase 12.
- Full 2700 strength may not be reached on low-end hardware within mobile budgets.
- Offline TTS depends on the device's installed voice data. GMaster never uses network
  speech; when no offline English voice exists it shows a clear message and stays
  fully usable in text. No speech engine is bundled (size trade-off recorded in
  `PROJECT_PLAN.md`).
- Waydroid is installed but its image download is incomplete; the emulator is used
  visibly instead. The app does not depend on the test host.
- The bundled NNUE makes the APK about 96 MB; first engine use copies the net to app
  storage and is slower than later searches.
- The first engine use also copies the stockfish binary. Android 10+ exec rules are
  handled by shipping it as `libstockfish.so` with legacy packaging.

## Open design questions (resolve before the relevant phase)

- **Phase 2:** ~~final piece artwork license~~ — Phase 2 ships Unicode glyphs; choose
  original vectors vs GPLv3 Merida set during a later polish phase.
- **Phase 3:** ~~exact Stockfish version/net and whether to ship armv7~~ — resolved:
  `sf_19` with `nn-1a298aa575a0.nnue`; x86_64 + arm64-v8a only.
- **Phase 5:** Android TTS only vs bundled offline engine; size/quality trade-off.
- **Phase 7:** ~~puzzle seed size and motif balance; optional pack format~~ — resolved:
  240 puzzles, 16 motifs, balanced rating bands; pack import deferred.
- **Phase 9:** analysis depth presets for low/mid/high devices.
- **Phase 12:** Aero blur fallback strategy and API support.
- **Phase 15:** release signing key handling (local, not committed).

## Housekeeping

- [x] Add `.gitignore` (build/, .gradle/, local.properties, keystore secrets, *.iml).
- [ ] Initialize git repository inside GMaster (optional; ask user).
- [ ] Add `CONTRIBUTING.md`, `LICENSE`, `THIRD_PARTY_NOTICES.md` in Phase 1/15.
- [ ] Add CI script (`scripts/verify.sh`) by Phase 2.
