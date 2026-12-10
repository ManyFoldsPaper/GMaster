# GMaster

GMaster is an offline-first, open-source Android chess training platform. It combines a
local Stockfish engine, five distinct coaches, structured lessons, verified puzzles,
post-game analysis, adaptive training, and coach-versus-coach battles. Everything that
matters works without an internet connection.

> **Project status: release 0.8.0 — the Phase 7 feature set plus real-device polish:
> sound effects, five bundled neural coach voices, White/Black side choice and
> chess.com-style piece artwork.**

## What works now (0.8.0)

- **Verified puzzle trainer** — 240 tactical puzzles across 16 motifs (mate in 1/2/3,
  fork, pin, skewer, discovered attack, deflection, removing the defender, sacrifice,
  defence, endgame, quiet move, opening, long calculation, master level). The bundled
  CC0 Lichess seed is imported offline, every line is replayed on the app's own 0x88
  engine in the test suite, and the import pipeline additionally confirms solutions
  with Stockfish. The player shows the objective and side to move, validates moves,
  accepts alternative mates, offers two escalating hints, retry, solution reveal and a
  factual explanation, rotating all five coach voices.
- **Honest progress** — a local puzzle rating (Elo against the puzzle's Lichess rating,
  reduced by hints), attempt history, daily streak, due-review queue with Leitner-style
  spacing, per-motif progress, and a recommender that prefers due reviews then puzzles
  near your rating. All of it is stored in Room and DataStore and survives relaunch.

- **Five coaches** with distinct voices, profiles, and persisted selection. Each move is
  explained from board facts (development, centre control, attacks, castling, captures),
  and the bundled engine reviews the student's move for inaccuracies, mistakes, and
  blunders — quoting the evaluation change and the better move. Reviews are real
  Stockfish searches, run on-device and offline. Tap the coach strip to read the full
  comment without resizing the board.
- **Distinct playing styles** — Tabeen attacks, Matthew builds positionally, Radit hunts
  tactics, while ManyFolds and Ira always play the engine's best move. Style only
  reorders engine-approved moves inside a centipawn-loss budget, so it never inflates a
  coach's strength. Brilliant sacrifices, forks, pins, opening deviations and endgame
  slips are recognised from real board facts, and each game ends with an accuracy
  summary built from the moves that were actually reviewed.
- **Offline neural coach voices** — five distinct speakers come from one bundled
  multi-speaker VITS model (LibriTTS-R, 904 speakers) running through sherpa-onnx on the
  device. Each coach has a different speaker plus its own pitch and pace; no Android
  TTS engine and no network are used. Settings include enable, volume, speed and a
  preview for every coach; gameplay has a repeat button.
- **Sound and haptics** — short generated cues for taps, moves, captures, checks,
  results and puzzles, with independent enable/volume controls; optional haptics on
  moves and important actions.
- **Piece artwork** — bundled Staunty pieces drawn from PNGs at every board size,
  instead of Unicode glyphs. Attribution and licence are shown in Settings.
- **Choose White or Black** against Stockfish. The engine takes the opposite side, the
  board opens from your view, and clocks, labels and coach reviews follow the choice.
- **First-launch assessment** — a mandatory gate with eight verified tactical positions
  and two short games against the bundled engine. It produces a practice estimate with a
  range (never a FIDE rating), stores the full breakdown in Room, and unlocks the app
  only when finished. Settings can reopen it as a reassessment, and the profile screen
  keeps every estimate with its date.

- **Real Stockfish 19, built from source** with NDK 27 for `arm64-v8a` and `x86_64`.
  The engine binary and NNUE network ship inside the APK; no download and no internet
  permission is used.
- A UCI client that starts and handshakes with the engine, sets options, sends positions,
  runs bounded searches, reads MultiPV lines and centipawn/mate scores, cancels with
  `stop`, watches for hangs/crashes and restarts cleanly.
- **Play vs Stockfish**: choose White or Black; the engine takes the other side. The game
  screen shows a real evaluation (White POV), search depth, a thinking state and a retry
  action.
- **16 difficulty levels from 100 to 2700.** Below 1320 the ladder uses Skill Level plus
  depth/node caps and a bounded choice among MultiPV candidates; at and above 1320 it uses
  `UCI_LimitStrength`/`UCI_Elo`. Ratings are provisional until Phase 14 calibration.
- Local two-player mode remains available from Play.

## Core already in place (Phase 2)

- A complete 0x88 chess engine in pure Kotlin: legal move generation, castling, en
  passant, promotion, check/checkmate/stalemate, threefold repetition, fifty-move rule,
  insufficient material, FEN, SAN, UCI and PGN import/export.
- Perft reference suites for the start position, Kiwipete and four tactical positions.
- A Compose chessboard with tap-to-move, drag-and-drop, legal-move dots, last-move and
  check highlights, coordinates, flip, a 170 ms move animation and a promotion picker.
- Move list, undo (cancels the engine reply too), resign, rematch, captured-material
  display and a result dialog.
- 1/10/30/60-minute and unlimited clocks with flag detection; clock state survives
  rotation through the ViewModel.
- Finished games are written to the local Room database with full PGN and appear in
  Progress and on Home.

## What GMaster will be

- A native Kotlin + Jetpack Compose application (Material 3).
- A complete chess app with correct rules, clocks, undo, promotion, and polished board.
- Stockfish-powered analysis, opponent play, difficulty control, and post-game review.
- Five coaches with real personalities and distinct playing styles:
  **Tabeen**, **Matthew**, **ManyFolds**, **Radit**, and **Ira**.
- A mandatory first-launch assessment that estimates playing strength from several
  positions and actual games — never from a single move.
- A full Learn curriculum, personalized lessons, adaptive training, and Coach Battles.
- Four genuinely different themes — Chess.com Default, Material 3 Expressive,
  Android 4/Holo, and Windows 7 Aero — each restyling the whole app, not just the board,
  and each matching its reference look: dark charcoal Chess.com chrome, a pastel
  Material You collage, a Holo blue action bar over black lists, and glossy Aero glass
  gradients. **Chess.com Default** is the default. Theme-specific motion and live
  previews are Phase 12.
- Optional tablet layout (off by default), accurate clocks, and local voice output.
- No accounts, no cloud dependency, no tracking.

### Honest scope statement

GMaster is designed to support serious improvement, including for a 100-Elo player.
It does not and cannot guarantee a specific rating gain in two months. Progress depends
on practice time, consistency, and the player. All estimates shown in the app are
*estimated playing strength*, not official FIDE ratings.

## Download

The latest milestone build and full source archive are published under
[GitHub Releases](https://github.com/ManyFoldsPaper/GMaster/releases). The
`v0.7.0-phase7` release contains an installable APK (signed with the Android
debug key for testing), the complete source zip, and SHA-256 checksums.

## Documentation

| File | Contents |
| --- | --- |
| [`PROJECT_PLAN.md`](PROJECT_PLAN.md) | Vision, success criteria, phase roadmap, risks |
| [`ARCHITECTURE.md`](ARCHITECTURE.md) | Technical design and decision records |
| [`DEVELOPMENT_LOG.md`](DEVELOPMENT_LOG.md) | Chronological build log and test results |
| [`TODO.md`](TODO.md) | Current work, backlog, and known limitations |
| [`docs/ENVIRONMENT.md`](docs/ENVIRONMENT.md) | Inspected toolchain and machine facts |

## Environment (verified 2026-12-05)

| Component | Finding |
| --- | --- |
| OS | Arch Linux, kernel 7.3.6-arch1-1, Wayland/KDE Plasma |
| CPU / RAM / Disk | 4 cores / 7.6 GiB / 197 GiB free on `/` |
| JDK | Temurin 25 default; **Temurin 17** available and selected for builds |
| Gradle | 8.13 distribution cached (no system `gradle`) |
| Android SDK | platform 35, build-tools 34/35, NDK 27.0.12077973 |
| Emulator | Android Emulator 37.2.13 + `android-35 google_apis x86_64`; AVD `GMaster_API_35` at 720×1280 with host GPU (Mesa Intel HD 4400), ~15–50 ms frames |
| Waydroid | Package installed, binderfs works. Image init is incomplete: the 847 MB system image download ran at ~10–30 KB/s and did not finish. Not yet used for testing. |
| ADB | 37.0.3 |
| Network | Available (used for dependencies/source acquisition; not required at runtime) |

See [`docs/ENVIRONMENT.md`](docs/ENVIRONMENT.md) for details and the Waydroid constraint.

## Planned build stack

- Kotlin 2.0.21, Jetpack Compose (BOM 2024.12.01), Material 3
- AGP 8.7.3, Gradle 8.13, JDK 17, compileSdk/targetSdk 35, minSdk 24
- Room + KSP, DataStore, Navigation Compose, Coroutines/Flow
- Stockfish built from source with the Android NDK for `arm64-v8a` and `x86_64`
  (plus `armeabi-v7a` if size/testing allows)
- License: **GPL-3.0-or-later** (required for comfortable Stockfish distribution)

## Build and test

```bash
git clone https://github.com/ManyFoldsPaper/GMaster.git
cd GMaster
# Point Java at a JDK 17 install; set the Android SDK path in local.properties.
export JAVA_HOME=/path/to/jdk17
echo "sdk.dir=$ANDROID_SDK_ROOT" > local.properties
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest                    # JVM tests
./gradlew :app:connectedDebugAndroidTest            # with the emulator running
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.gmaster.app.debug/com.gmaster.app.MainActivity
```

The debug APK is `app/build/outputs/apk/debug/app-debug.apk` (about 96 MB because the
NNUE network is bundled). The current AVD is `GMaster_API_35`; start it with `-gpu host`
for usable performance. Run only the real-engine acceptance tests with:

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.gmaster.app.engine.StockfishEngineTest
```

The first engine use copies the ~94 MB network into app storage, so the first search can
take noticeably longer than later ones. Engine source, the GPL text and the exact build
script are in `engine/` and in the app's `assets/engine/`.

## Testing policy

- Unit tests for chess rules (perft), SAN/PGN round-trips, clocks, and game flow.
- Engine integration tests against the real Stockfish binary (no mocked evaluations).
- Instrumented tests for Room, the Compose board, onboarding gate, and core flows.
- Visible emulator testing on the user's desktop, with screenshots and logs.
- No feature is marked complete until it runs. Unfinished work is listed in `TODO.md`.

## License and attribution

GMaster is released under the GNU General Public License v3.0 or later.
Stockfish is GPL-3.0-or-later; its pinned `sf_19` source archive, the GPL text and the
NDK build script are shipped inside the APK assets and in `engine/`. Puzzle data will come from
verified open sources (planned: Lichess puzzle database, CC0) with attribution.
Chess piece artwork will use an open license (planned: Cburnett, CC BY-SA 3.0) or
original assets. Phase 2 renders Unicode chess glyphs from the system font; they are
not Chess.com assets. No Chess.com trademarks or proprietary assets are used.
