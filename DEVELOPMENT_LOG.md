# GMaster — Development Log

## 2026-12-05 — Phase 0: Environment inspection and architecture

### Work performed

1. Inspected the requested project location.
   - `/home/rayyan/AITOOLS/GMaster` did **not** exist.
   - Created only `/home/rayyan/AITOOLS/GMaster` and `/home/rayyan/AITOOLS/GMaster/docs`.
2. Inspected the host and toolchain:
   - Arch Linux, kernel `7.3.6-arch1-1`, Wayland + KDE Plasma, 4 cores, 7.6 GiB RAM.
   - `/` has ~197 GiB free; no risk to user data.
   - Default JDK is Temurin 25; **Temurin 17** also installed at
     `/home/rayyan/AITOOLS/android/jdk` and selected for Gradle.
   - No system `gradle`; Gradle 8.13 distribution is cached in
     `~/.gradle/wrapper/dists/gradle-8.13-bin/...`.
   - Android SDK at `/home/rayyan/AITOOLS/android/sdk`: platform 35, build-tools
     34.0.0/35.0.0, **NDK 27.0.12077973**, emulator, system image
     `android-35/google_apis/x86_64`, platform-tools.
   - Second SDK at `/home/rayyan/android-sdk` contains cmdline-tools 12.0 (sdkmanager,
     avdmanager). Useful for AVD creation.
   - ADB 37.0.3 works; `/dev/kvm` exists and the emulator reports KVM usable.
   - Network access to Google Maven and Maven Central works (for dependencies only).
3. Inspected prior Android workspace (`/home/rayyan/AITOOLS/android`) for compatible
   versions. It uses AGP 8.7.3, compileSdk 35, NDK 27; its Gradle cache confirms
   Kotlin 2.0.21 and Compose BOM 2024.12.01 are already available.
4. Checked Waydroid:
   - Not installed as a package or binary; no `/var/lib/waydroid`.
   - `extra/waydroid 1.6.3-1` is available in the Arch repos.
   - Kernel config: `# CONFIG_ANDROID_BINDER_IPC is not set`,
     `CONFIG_ANDROID_BINDER_IPC_RUST=y`, `CONFIG_ANDROID_BINDER_DEVICES=""`.
   - No `binder_linux` module anywhere under `/lib/modules`; no `/dev/binder*`.
   - Conclusion: installing the package alone will not make Waydroid boot. A kernel or
     binder-module change is required. **Not attempted** (system-level, needs approval).
5. Checked for Stockfish: no system binary or project copy. Integration will build from
   pinned source with the installed NDK (Phase 3). No downloads or installs were made.
6. Verified no changes outside the project directory: only reads and the creation of the
   project docs.

### Decisions made

- Build stack pinned to installed/cached versions:
  AGP 8.7.3, Gradle 8.13, Kotlin 2.0.21, Compose BOM 2024.12.01, compile/target 35,
  minSdk 24, JDK 17, NDK 27.
- Single `:app` module with clear package boundaries and manual DI (ADR-001).
- Pure Kotlin 0x88 rules engine with perft as the correctness gate (ADR-002).
- Stockfish as a bundled native executable driven over UCI, isolated in a subprocess
  (ADR-003).
- Fact-bound, template-based coach dialogue; no on-device generative LLM (ADR-004).
- GPL-3.0-or-later for GMaster for clean Stockfish compliance (ADR-005).
- DataStore for preferences; Room for records (ADR-006).
- Testing: Android Emulator with a visible window while Waydroid is blocked by the
  kernel (ADR-007). No app design depends on the test host.

### Verification performed

- Read-only environment checks only. No APK was built (there is no code yet).
- Confirmed Gradle 8.13 starts; noted JDK 25 warning and chose JDK 17 for builds.
- Confirmed SDK platforms/build-tools/NDK paths and KVM usability.
- Confirmed the binder/Waydroid blocker from kernel config, module absence, and device
  nodes rather than assuming.

### Bugs / blockers discovered

1. **Waydroid unavailable:** the current kernel has no binder IPC and no binder module.
   Workaround for now: visible Android Emulator. A kernel change requires user
   approval and is explicitly out of scope for Phase 0.
2. **JDK mismatch risk:** default JDK 25 with Gradle 8.13/AGP 8.7.3 is not the supported
   combination. Mitigation: pin JDK 17 in `gradle.properties`/build environment.
3. **Stockfish not yet built:** expected; Phase 3. NDK 27 is present.
4. **No AVD yet:** the system image and emulator exist; an AVD must be created in
   Phase 1 with the installed `avdmanager`.
5. **Offline TTS uncertainty:** depends on the device's installed voice data; will be
   measured in Phase 5. No false promise of distinct offline voices yet.

### Files created

- `README.md`
- `PROJECT_PLAN.md`
- `ARCHITECTURE.md`
- `DEVELOPMENT_LOG.md`
- `TODO.md`
- `docs/ENVIRONMENT.md`

### Next phase

Phase 1 — Android bootstrap, navigation, settings foundation, first APK. **Not started.**
Awaiting explicit approval.

---

## 2026-12-05 — Phase 1: Android bootstrap, navigation, settings, first APK

### Objectives

Create a buildable Compose app with the final package layout, navigation shell, DataStore
settings, Room skeleton, and a visible first APK install.

### Implemented

- Gradle 8.13 wrapper, version catalog, JDK 17 pin, `:app` module, AGP 8.7.3,
  Kotlin 2.0.21, Compose BOM 2024.12.01, compile/target 35, minSdk 24.
- Manual DI (`AppContainer`), application class, `MainActivity` with splash + edge-to-edge.
- Chess.com-inspired theme tokens (`Color.kt`, `Type.kt`, `Theme.kt`), five coach accents.
- Seven destinations: Home, Play, Puzzles, Learn, Coach Battles, Progress, Settings.
  Bottom bar plus top-bar actions for Battles/Settings; navigation rail in Tablet Mode
  landscape.
- DataStore settings (theme, tablet mode, coach, difficulty, timer, voice) with reset.
- Room database skeleton (`GameRecordEntity`, DAO, database) with exported schema.
- Honest phase-preview screens with no dead controls; animated splash; adaptive icons.
- Reusable components: section cards, coach avatars, badges, dropdowns, switches,
  metric tiles, banners.

### Build

- `JAVA_HOME=/home/rayyan/AITOOLS/android/jdk ./gradlew :app:assembleDebug`
- Result: **BUILD SUCCESSFUL**; APK ~18 MB at
  `app/build/outputs/apk/debug/app-debug.apk`.
- Note: the pre-existing NDK installation lacks `llvm-strip`. Phase 1 has no project
  native code, so `packaging.jniLibs.keepDebugSymbols` keeps dependency `.so` files
  unstripped and avoids the broken NDK. Phase 3 will install a complete NDK.

### Tests

- JVM: `DomainModelTest` — 4 tests passed (16 difficulties, 5 time controls, 5 coaches,
  theme defaults).
- Instrumented: `GMasterDatabaseTest` — 2 tests passed on the emulator (insert/count,
  clear).
- Visible emulator (AVD `GMaster_API_35`, 720×1280, `-gpu host`, Mesa Intel HD 4400):
  - All seven destinations opened; screenshots stored in `artifacts/screenshots/`.
  - DataStore persisted `Ira / 100 Elo / 10 min` across force-stop and relaunch.
  - Tablet Mode OFF + landscape → bottom bar; ON + landscape → navigation rail.
  - Rail scrolls to reach Coach Battles, Progress, Settings at short landscape heights.
  - Reset-settings and clear-history confirmation dialogs render and dismiss.
  - No app crash or ANR in logcat; Room database created on device.

### Bugs found and fixed

1. **Emulator at ~1 fps.** It was running SwiftShader software rendering while the host
   RAM was exhausted (swap full). Fix: `-gpu host` (Mesa Intel HD 4400), 720×1280 AVD,
   stop idle Gradle/Kotlin daemons. Frame times dropped to ~15–50 ms.
2. **Duplicate screen titles.** Top app bar and page content both displayed the title.
   Removed the in-content headings.
3. **Inconsistent Battles label.** Top bar said “Battles” while content said “Coach
   Battles”. Unified on “Coach Battles”.
4. **Navigation rail clipped and unscrollable.** The inner column wrapped its full
   content height inside a shorter rail. Replaced it with a `LazyColumn` filling the
   rail height, so all seven destinations are reachable at 360 dp height.
5. **Home quick-action text wrapped awkwardly.** “Choose a coach” → “Pick a coach”.
6. **Deprecated `VolumeUp` icon.** Switched to the auto-mirrored variant.

### Waydroid

- Installed `waydroid`; mounted binderfs (`/dev/binderfs/anbox-binder` present) and
  enabled `waydroid-container`.
- `waydroid init` did not finish: the 847 MB system image download from SourceForge ran
  at ~10–30 KB/s. No images, so Waydroid is not initialized.
- This is a network-speed issue, not a kernel issue. The app is tested on the emulator;
  Waydroid can be retried later without code changes.

### Remaining / deferred

- Waydroid images (optional testing path).
- Stockfish, coaches, voice, assessment, puzzles, lessons, analysis, battles, themes,
  tablet side-by-side panes, release hardening — later phases.
- `gradle.properties` pins the machine-specific JDK path; document for portability
  before release.

### Documentation updated

`README.md`, `PROJECT_PLAN.md`, `TODO.md`, `DEVELOPMENT_LOG.md`, `docs/ENVIRONMENT.md`.

### Next phase

Phase 2 — chess core, board UI, clocks. Proceeding per user approval.

---

## Template for future entries

```
## YYYY-MM-DD — Phase N: <title>

### Objectives
### Implemented
### Files changed
### Build
- Command:
- Result:
### Tests
- Automated:
- Manual/visible:
### Bugs found
### Bugs fixed
### Remaining / deferred
### Documentation updated
### Next phase
```

---

## 2026-12-05 — Phase 2: chess core, playable board, clocks

### Objectives
- Implement a correct offline chess core (rules, FEN, SAN/PGN/UCI, clocks).
- Ship a playable local two-player board with tap, drag, promotion, undo, flip,
  resign, rematch, move list and captured material.
- Persist finished games to Room with a real PGN.
- Verify everything visibly on the emulator and with automated tests.

### Implemented
- `domain/chess/ChessTypes.kt` — `Side`, `Pieces`, 0x88 `Sq`, `Move`, `GameStatus`.
- `domain/chess/Board.kt` — FEN load/save, legal move generation, make/unmake,
  castling, en passant, promotion, repetition key, insufficient material, perft.
- `domain/chess/Notation.kt` — disambiguated SAN, PGN writer, strict PGN reader
  (headers, comments, variations, NAGs, FEN start), UCI parse/format.
- `domain/game/ChessClock.kt`, `ChessGame.kt` — countdown clocks, flag detection,
  history with SAN/FEN snapshots, undo, draws, resignation, timeout, PGN.
- `ui/components/ChessBoard.kt` — Canvas board, tap + drag, legal dots, last-move
  and check highlights, coordinates, 170 ms move animation, promotion picker.
- `ui/screens/GameScreen.kt`, `ui/viewmodel/GameViewModel.kt` — portrait and wide
  landscape layouts, clocks, move strip/list, dialogs, Room persistence.
- `ui/screens/PlayScreen.kt` — honest local-play entry point; Home/Progress updated
  with the real game count.

### Bugs found and fixed during visible testing
1. **Hollow-looking pieces.** `TextStyle(drawStyle = Stroke)` did not reliably
   produce a rim on this emulator, and the near-white fill matched the light
   square. Fixed by drawing a slightly larger glyph (1.16×) in the outline colour
   under an opaque fill, and raising the fill contrast.
2. **Move strip stuck on “No moves yet”.** The snapshot exposed the mutable
   `historyList`, so Compose saw the same list instance and skipped the update.
   Fixed by publishing `game.history.toList()`.
3. **Board lag while dragging.** The whole position was re-measured and redrawn
   every frame, and legal moves were regenerated on every 120 ms clock tick.
   Fixed by caching the static board in an `ImageBitmap` (moving piece drawn on
   top), caching the `TextMeasurer`, and caching legal moves per position key.
   Emulator drag frame time improved from ~48 ms to ~28 ms median.
4. **Board test coordinates.** The Compose test assumed the board started at (0,0)
   and ignored the outer coordinate margin; updated to use the real geometry.

### Build
- Command: `JAVA_HOME=/home/rayyan/AITOOLS/android/jdk ./gradlew :app:assembleDebug`
- Result: BUILD SUCCESSFUL; debug APK installed on `GMaster_API_35`.

### Tests
- JVM: 46 tests pass (perft start depth 4, Kiwipete, positions 3–6, FEN, SAN,
  PGN/UCI, clocks, game flow, repetition, fifty-move, ViewModel taps, formatting).
- Instrumented: 4 tests pass (Room DAO ×2, Compose board taps ×2).
- Visible emulator checks: startup, Home/Play, start game, tap + drag, castling,
  flip, undo, resignation with saved result, Progress count, rotation to the
  board + side-panel landscape layout. Screenshots in `artifacts/screenshots/`.

### Remaining / deferred
- No engine opponent yet (Phase 3); the board is local two-player.
- Unfinished games are not restored after process death.
- No increment/Fischer time controls yet.
- Promotion was covered by unit tests, not walked through on the emulator.
- Unicode glyphs remain placeholders for original vector artwork.

### Documentation updated
`README.md`, `PROJECT_PLAN.md`, `TODO.md`, `ARCHITECTURE.md`, `docs/ENVIRONMENT.md`,
and this log.

### Next phase
Phase 3 — Stockfish integration, real analysis, coached opponent, difficulty.
Stop for user approval first.

## 2026-12-06 — Phase 3: real Stockfish opponent, evaluation, difficulty, whole-app themes

### Objectives
Ship a real, offline Stockfish engine (binary + NNUE + GPL source offer), a UCI client
that never blocks the UI, an opponent with 16 provisional strengths from 100 to 2700,
and real-engine acceptance tests on the x86_64 emulator. Also address the user's Phase 2
follow-up: theme selection must restyle the whole app, not only the board.

### Stockfish build and packaging
- Pinned `sf_19`, network `nn-1a298aa575a0.nnue`.
- Installed NDK `27.0.12077973` from the official zip (the command-line-tools NDK stub
  was broken and bypassed).
- Built with `EXTRACXXFLAGS="-DNNUE_EMBEDDING_OFF"` so each binary is about 1.4 MB and
  loads the external net via `EvalFile`.
- Shipped as `jniLibs/x86_64/libstockfish.so` and `jniLibs/arm64-v8a/libstockfish.so`
  with `useLegacyPackaging = true` and `extractNativeLibs="true"`, because Android 10+
  blocks executing files from the writable app data directory.
- Assets include the 94 MB net, GPL text, a 296 KB `sf_19` source archive and
  `ENGINE_NOTICE.txt`; `engine/build-stockfish.sh` reproduces the build.
- Debug APK builds at about 96 MB.

### Engine layer
- `UciProtocol`: UCI move parsing and validation against the app's legal moves, score and
  mate parsing (mate represented as ±100000 centipawns).
- `UciEngine`: process start, `uci`/`isready` handshake, options, `position`, `go`,
  MultiPV, cancellation with `stop`, request IDs, watchdog, crash restart and
  `ucinewgame`. All I/O runs on `Dispatchers.IO`.
- `StockfishInstaller`: copies the binary and net to `filesDir/engine`, sets the
  executable bit, records the reported engine name.
- `EngineRepository`: exposes analysis/opponent requests and budgets.
- `DifficultyLadder`: 10 weak levels (Skill + depth/node caps + bounded MultiPV choice)
  and 6 limited levels (`UCI_LimitStrength`/`UCI_Elo`) at and above 1320.
- `GameViewModel`/`GameScreen`: engine opponent (human White), thinking state, real eval
  and depth, retry after failure, undo cancelling both plies, resign/leave safety, and
  the existing local two-player mode.
- Play screen exposes the engine/two-player switch and honest offline copy.

### Whole-app themes (user follow-up)
- `ThemeVisuals` now defines a complete Material 3 color scheme, `GMasterColors` board
  palette, `Shapes` and `Typography` for all four themes.
- Chess.com Default, Material 3 Expressive, Android 4/Holo and Windows 7 Aero are all
  selectable and persisted. The selection restyles Home, Play, Game, Puzzles, Learn,
  Progress, Settings, cards, buttons, the board and system-bar icon contrast.
- Fixed board coordinate placement: rank labels were offset into the first file; they now
  sit in the margin and use the theme's muted text color, so they are legible in every
  theme, including the dark Holo theme.
- Design work rather than the Phase 12 schedule was pulled forward; theme-specific
  motion, Aero glass/blur, per-theme pieces and previews remain Phase 12.

### Bugs fixed during verification
1. **Engine shutdown noise:** closing pipes during cancellation surfaced an `IOException`
   from the reader coroutine. It is now treated as expected shutdown, while real
   cancellation still propagates.
2. **Coordinate contrast/placement:** dark-theme coordinates nearly disappeared on light
   squares and rank labels were drawn inside the board. Fixed as described above.
3. **Home copy:** the hero still said "Phase 2 / playable board" and promised future
   Stockfish; updated to the real Phase 3 status.

### Build
- Command: `JAVA_HOME=/home/rayyan/AITOOLS/android/jdk ./gradlew :app:assembleDebug`
- Result: BUILD SUCCESSFUL; debug APK installed on `GMaster_API_35`.

### Tests
- JVM: 61 tests pass, 0 failures.
- Instrumented: 8/8 pass in one run — 2 Compose board tests, 2 Room DAO tests and the
  4 real-engine tests (real evaluation with PV, mate-in-one `Ra8#`, legal moves at both
  100 and 2700, and a bounded answer time).
- Self-play harness: 6 games × 60 plies at a 2 s budget; 2700 scored 5–1 against 100.
  This is a directional sanity check only; the sample is far too small to calibrate.
  Full calibration stays in Phase 14.
- Visible emulator: engine replies, thinking/eval/depth updates, undo, local two-player
  mode, and every theme on Home, Play, Settings and Game. Screenshots captured during
  the session.

### Remaining / deferred
- Difficulty labels are provisional (Phase 14).
- Aero glass/blur, theme motion, per-theme piece sets and preview tests (Phase 12).
- Physical arm64 battery/thermal measurement.
- Unfinished-game persistence across process death and Fischer increments (Phase 2
  follow-ups).

### Documentation updated
`README.md`, `PROJECT_PLAN.md`, `TODO.md`, `ARCHITECTURE.md`, `docs/ENVIRONMENT.md`,
and this log.

### Next phase
Phase 4 — five coaches, personalities, dialogue and bounded playing styles.
Stop for user approval first.

---

## 2026-12-06 — Theme rework: match the four supplied references

**Trigger.** User review of the first whole-app theme pass: the themes changed accent
colors but did not look like the four reference images. The requirement is now that each
theme reproduces its reference's structural appearance, chrome and palette — not just a
recolor.

**What changed (design/structure, per theme):**
- **Chess.com Default** — dark charcoal app shell (`#302E2B` background, `#262421`
  surfaces/top bar/bottom nav), light-on-dark text and icons, green `#81B64C` accents and
  hero gradient, cream/green board (`#EEEED2`/`#769656`). No branding or assets used.
- **Material 3 Expressive** — cream `#FBF7EE` canvas, teal `#006B5E` hero with overlapping
  tonal blobs, mint/sage/coral tonal cards (`#CDEDE4`/`#DCE8D2`/`#FBDDD3`), very rounded
  shapes and type, floating pill bottom nav with a selected capsule.
- **Android 4 / Holo** — blue `#33B5E5` action bar with white title, black content,
  dark square list-style cards with thin dividers, uppercase blue section headers,
  cyan/green/orange accents, square corners, compact system type.
- **Windows 7 Aero** — glossy blue glass gradient top bar with a white highlight band,
  translucent white window-like cards with blue borders and soft elevation, a sky-to-white
  desktop background gradient, and a Windows-blue taskbar-style bottom nav with a
  translucent selected pill.

**Architecture changes:**
- `ThemeStyle` enum (`CHESS_COM`, `MATERIAL3`, `HOLO`, `AERO`) lets components branch on
  structure instead of only reading colors.
- `GMasterColors` gained `topBarColor`/`onTopBarColor`/`topBarSubtitleColor`/`topBarBrush`,
  `bottomBarColor`/`onBottomBarColor`/`bottomBarBrush`, `navIndicatorColor`,
  `navSelectedColor`/`navUnselectedColor`, `backgroundBrush` and card tint/border tokens.
- `GMasterTheme` paints a root background brush; `Scaffold` is transparent.
- `GmTopBar`, `GmBottomBar`/`GmNavigationRail` and the shared `GmSectionCard` /
  `QuickActionCard` now render per-theme chrome, shapes and elevation.
- Per-theme typography scales (`ExpressiveTypography`, `HoloTypography`,
  `AeroTypography`) and shape sets (`ExpressiveShapes`, `HoloShapes`, `AeroShapes`).
- **Launch flash fix:** `SettingsViewModel.settings` now starts `null`; the app shows a
  matching splash until DataStore delivers the saved theme, so a saved non-default theme
  no longer flashes the default for a frame or two. Aero also forces light system-bar
  icons because its chrome is dark glossy blue despite being a light Material theme.

**Verification:**
- JVM: 61 tests pass, 0 failures.
- Instrumented: 8/8 pass in one run (2 board, 2 Room, 4 real-engine).
- Visibly checked all four themes on Home, Play, Game and Settings on `GMaster_API_35`;
  screenshots saved to `artifacts/screenshots/theme-{chesscom,m3,holo,aero}-*.png`.
- Launch-flash check: force-stop and relaunch on a saved non-default theme shows the
  saved theme directly.

**Still open (Phase 12):** theme-specific motion, real Aero blur with a performance
fallback, per-theme piece art and live previews, tablet-width screenshots.

---

## 2026-12-06 — Phase 4.5: coach profiles and factual dialogue (half of Phase 4)

**Why a half-phase.** The user's limits were close, so Phase 4 was split into a clean,
shippable first half (4.5) and a deferred second half (4.75), rather than leaving a
half-built coach system at the end of the budget.

**Delivered:**
- `CoachProfile` (domain) with bio, style summary, default strength and voice pitch/rate
  for all five coaches; `CoachProfiles.of(id)` is the single source of truth.
- `CoachProfileDialog` opened from an info button on each Play-screen coach card.
- `CoachEvent` sealed model for board-verified facts: game start, moves, captures,
  promotions, checks, missed mate-in-one, mate, stalemate, draws, resignation, timeout.
- `GameEventDetector` derives the latest event from history using pure move generation;
  missed mate-in-one is an exact search over legal moves, not a heuristic.
- `DialogueComposer` gives each coach a distinct voice with variable binding to the real
  move/piece/result; Ira uses a ≤4-word vocabulary but the same facts.
- `CoachCommentary` + a `CoachStrip` on the Game screen (portrait and wide) shows the
  pre-game, in-game and post-game line. Cached by history+status so it does not flicker
  while the clock ticks.
- Tests: 14 new JVM tests covering missed-mate detection, capture/check detection from
  real games, and dialogue fact-correctness (piece naming, no false mate/check claims,
  Ira brevity, coach distinctness).

**Verification:**
- JVM: 75 tests pass, 0 failures (61 previous + 14 new).
- Instrumented: 8/8 pass in one run (2 board, 2 Room, 4 real-engine).
- On device: profile dialog (bio/style/strength/voice), pre-game line, and live
  in-game line after `1.e4 Nc6` → "Nc6. I want an attack." Screenshots:
  `artifacts/screenshots/phase45-coach-{pregame,commentary,profile}.png`.

**Deferred to Phase 4.75:** centipawn-loss blunder/brilliant detection, fork/pin/
opening-deviation/endgame-error events, style-biased move selection within a
centipawn-loss budget, and voice playback (Phase 5).

---

## 2026-12-06 — Game screen: stable, larger board + opponent clock pacing

**Board shrank during play.** The board takes the leftover vertical space, but the
player bars grew a second line when captured pieces appeared and the coach strip wrapped
variable-length lines, so every capture/reply stole room from the board.
- Player bars are now single-line with a fixed height; captured pieces render inline in
  a fixed-height, horizontally scrolling row.
- The coach strip is a fixed 38dp single line with ellipsis.
- The engine strip is only shown while the engine is preparing or has an error; in normal
  play the eval is already in the status row. This removes a whole row.
- Result: the portrait board grew from ~384px to ~510px and no longer changes size as the
  game progresses.

**Opponent replied instantly / clock frozen near 10:00.** Low levels stop on a small node
cap in a few milliseconds, so they never spent their own clock.
- Added `DifficultyLadder.minimumThinkMillis(difficulty, remaining)`: a strength-scaled
  700–1600ms "thinking" pause, clipped to ≤1/40 of the remaining clock.
- `GameViewModel` keeps the real search result, then waits out the remaining think time
  (clock running, "Stockfish is thinking…" shown) before applying the move. After
  `1.e4 e5` the opponent now shows 9:59 instead of staying at 10:00.

**Verification:** JVM 76 tests pass (added a minimum-think-time bounds test); 8/8
instrumented pass. Screenshots: `artifacts/screenshots/phase45-board-bigger.png`,
`phase45-engine-thinking.png`, `phase45-engine-clock.png`.

---

## 2026-12-07 — Coaching that explains and corrects; natural move animation

**Coach lines explained nothing.** The coach only replayed the move's notation. It now
derives what the move accomplishes from the two positions and, after the move is played,
asks the real engine to judge it.

- `MoveExplanation` reads board facts only: development, centre occupation/control,
  attacked pieces, captures, checks, promotions and castling. Backed by a new exact
  `Board.pieceAttacks(from, target)` query that respects blockers.
- `MoveReview.classify` compares full-strength evaluations of the before/after positions
  and converts centipawn loss into best / good / inaccuracy / mistake / blunder from the
  student's point of view, quoting the engine's better move and the eval change.
- `GameViewModel` reviews only the student's moves, on the shared engine, queued after the
  opponent's search so it normally finishes during the opponent's thinking pause. The
  line appears instantly (explanation) and is replaced by the verdict when analysis
  returns. Cancelled on undo/rematch/resign.
- The coach strip is colour-coded (error red for mistakes/blunders) and taps open the
  full text in a dialog, so the board keeps its fixed height.
- Fixed a latent engine bug: `Skill Level` is sticky across searches, so a weak opponent
  could weaken evaluation/review. `configure()` now resets it to 20 for full-strength
  callers.

**Move animation looked glitchy.** The Animatable was snapped to 0 inside a
`LaunchedEffect`, so one frame drew the piece already on its destination before it jumped
back and slid — a visible flash on every move. It is now remembered keyed by the move, so
it starts at 0 before the first draw. Drag-and-drop moves no longer replay as a slide from
the original square, castling slides the rook with the king, and the easing is a gentler
200 ms curve. The cached static board layer is unchanged, so rendering stays cheap.

**Verification:**
- JVM: 94 tests pass (new `MoveExplanationTest`, `MoveReviewTest`, composer explanation/
  review tests, board attack-query tests).
- Instrumented: 8/8 pass.
- On device: `1.e4` → "Best move. e4 takes the centre. Keep it up!"; `2.Qh5` →
  "Qh5 is loose. Nf3 was stronger (+0.3 to -0.…"; `3.Qxf7+?` →
  "Blunder! Nc3 was the move (-0.2 to -9.0)." Full text in the tap-to-open dialog.
- Screenshots: `artifacts/screenshots/phase45-coach-review-best.png`,
  `phase45-coach-review-dialog.png`, `phase45-coach-inaccuracy.png`,
  `phase45-coach-blunder.png`, `phase45-coach-blunder-dialog.png`.

Note: instrumented runs clear app data, so the saved theme returns to the default after a
test session; normal use persists it.

---

## 2026-12-07 — Phase 4 closes: styles, brilliant/fork/pin events, post-game summary

**Coaches talked differently but played identically.** Every coach still used the same
difficulty ladder. `CoachStyle` now gives each one aggression/positional/tactical weights
and a centipawn-loss budget; `StyleSelector` scores each engine-approved MultiPV line from
board facts and samples within that budget.

- Tabeen rewards captures, checks and king pressure; Matthew rewards development, the
  centre and castling; Radit rewards forcing, forking play. ManyFolds and Ira keep
  `alwaysBest`, so the elite coaches stay objectively best.
- Weak levels are still capped by the ladder's own `cpWindow`; limited-strength levels by
  the coach's `cpBudget`. Style can reorder playable moves, never increase strength.
- `EngineRepository.chooseMove` takes an optional `CoachId`; `GameViewModel` passes the
  selected coach. Local two-player and analysis paths are untouched.

**Remaining event types.** `MoveExplanation` gained exact fork and pin detection, a
sacrifice check (a minor piece or better attacked and undefended where it landed), a
shallow curated `OpeningBook` for deviations, and a game phase for endgame slips. A
brilliant verdict is the engine's best move while deliberately hanging material; a bad
sacrifice is still a blunder. The composer names these facts, and the post-game line now
reports reviewed-move counts and an auditable accuracy figure instead of only a result.

**Verification:**
- JVM: 109 tests pass, including new `CoachStyleTest`, `OpeningBookTest`, brilliant vs bad
  sacrifice, accuracy and summary-count tests.
- Instrumented: 8/8 pass.
- On device: default Tabeen game answered `1.e4` with the Sicilian `1...c5`; `2.Qh5`
  produced "Qh5 is loose. Nf3 was stronger (+0.3 to -0.…"; resigning produced
  "Clean game! Accuracy 100%." from the single reviewed move.
- Screenshots: `artifacts/screenshots/phase4-style-opponent.png`,
  `phase4-review-verdict.png`, `phase4-postgame-summary.png`.

---

## 2026-12-07 — Phase 5: offline coach voice

**Silent coaches.** Speech was only a settings placeholder. The app now owns one
app-scoped `CoachVoice` (`AndroidTtsVoice`) and speaks every new explanation/verdict.

- Only voices with `isNetworkConnectionRequired == false` are accepted, after explicit
  English language checks. No network TTS, so airplane mode works.
- Per-coach pitch/rate comes from `CoachProfile`, multiplied by the user's global speed;
  volume is per utterance. `VoiceTunings` clamps everything to the platform's range.
- New lines use `QUEUE_FLUSH` and a transient may-duck audio-focus request, so a fresh
  verdict is never buried and music dips only while the coach talks. Focus is abandoned
  when the utterance finishes or fails.
- Lifecycle: playback stops on `ON_STOP`; the engine is app-scoped, so rotation does not
  restart it.
- Settings: enable switch, volume/speed sliders, engine status, and a preview for each
  coach. Missing offline data becomes a visible banner instead of silent failure.
- Game screen: speaks each new line once, with a speaker button (and a Repeat action in
  the full-text dialog). Settings are read through `rememberUpdatedState`, so moving a
  slider does not re-speak the current comment.

**Bundled engine:** eSpeak NG was evaluated and rejected. It would add tens of megabytes
and a second synthesis stack for no benefit on devices that already ship embedded voices.
The APK stays small; unsupported devices get the explicit text-only fallback.

**Verification:**
- Airplane mode on: Google TTS dispatched `en-au-x-aua-lstm-embedded`; later a cold start
  used `en-us-x-tpf-local`. Both are local voices.
- Logcat showed `requestAudioFocus` / `abandonAudioFocus` around each utterance, and two
  synthesis requests for one human move (instant explanation, then verdict).
- Speed changed to 1.5× and survived a cold restart; Preview for Tabeen/Ira synthesised.
- JVM: 113 tests pass (new `CoachVoiceTest`).
- Instrumented: 8/8 pass.
- Screenshots: `artifacts/screenshots/phase5-voice-settings.png`,
  `phase5-game-speaker.png`, `phase5-airplane-offline-voice.png`.

---

## 2026-12-07 — Phase 6: first-launch assessment and player profile

**A measured start.** The app previously opened straight to Home with no idea of the
player's level. A fresh install is now gated by a mandatory assessment.

- `AssessmentScreen` replaces the whole scaffold while `assessment_completed` is false:
  no bars, no back gesture (`BackHandler`), and the summary stays until Go to Home even
  though the completion flag has already flipped.
- Eight fixed tactical positions (back-rank mate, queen mate, knight fork, pin,
  skewer, promotion, remove-the-attacker, smothered mate). `AssessmentPuzzlesTest`
  verifies legality and the claimed mating/capture/check/promotion facts.
- Two short real-engine games (400 Elo as White, 800 as Black), capped at 30 plies or
  60 seconds, with resign and an engine-failure escape.
- `AssessmentEstimator`: 65% weighted tactics (400..2000) + 35% K=400 game updates
  starting at 800, clamped to 100..2700, always returned as low/centre/high.
- Persistence: Room `assessment_record` (DB v2, explicit 1→2 migration) is written
  before the DataStore completion flag, so a crash repeats rather than skips.
- `ProfileScreen` shows the current estimate and full history; Settings adds name,
  current estimate, View profile and a confirmed Reassess action.

**Bugs found while verifying on the emulator:**

1. The first assessment skipped the summary because the gate keyed only on the
   completion flag. Added an in-session flag so the summary is always seen.
2. Including the current Elo in the ViewModel key recreated the assessment when the new
   estimate was saved, resetting to the intro. The key is now only the attempt counter.
3. The assessment drew under the status bar; added status/navigation bar padding.

**Verification:**

- JVM: **121 tests pass** (8 new assessment tests plus the existing suite).
- Instrumented: **9/9 pass**, including assessment history ordering and the 1→2
  migration being exercised by the upgraded on-device database.
- Fresh install with `pm clear` showed First Launch; back was blocked; skipping all
  tactics and resigning both games produced **397 (247–547)**; the profile listed the
  record; a reassessment appended a second entry with a fresh session.
- Cold relaunch went straight to Home.
- Emulator was restarted after the original background process hit its two-hour limit.
- Screenshots: `artifacts/screenshots/phase6-assessment-intro.png`,
  `phase6-assessment-puzzle.png`, `phase6-assessment-game.png`,
  `phase6-assessment-summary.png`, `phase6-profile.png`,
  `phase6-settings-profile.png`, `phase6-back-blocked.png`.

---

## 2026-12-08 — hardware failure handoff and repository backup

The development laptop has an intermittent hardware/backlight fault (screen goes
black, the machine keeps running; moving the display cables temporarily restores
it). Work was stopped before Phase 7 so the project can move to a replacement
laptop without losing context.

- Confirmed the working tree was clean and `main` matched GitHub at `69cdb8e`.
- Created `nextlaptop/` next to the project with:
  - `HANDOFF.txt` — full environment, status, build/test/verify instructions,
    project map, invariants, Phase 7 next steps and troubleshooting.
  - `AI_CONTINUE_PROMPT.txt` — paste-in prompt for the next coding session.
  - `NEW_LAPTOP_CHECKLIST.txt` — one-page setup and baseline checklist.
  - `GMaster.bundle` — offline `git bundle --all` backup of the full history.
- Copied the three text files into `docs/` so they also live on GitHub.
- No app source or Phase 7 work was changed.

Resume by restoring the project on the new laptop, reading `docs/HANDOFF.txt`,
running the 121 JVM tests, and asking the user before starting Phase 7.

---

## 2026-12-08 — Phase 7: verified puzzles, progress and spaced repetition

### Data pipeline

- Wrote `tools/import_lichess_puzzles.py`. It reads the CC0 Lichess puzzle snapshot
  (via the 9,000-puzzle SchachKenner easy/medium/hard sample), maps Lichess themes to
  the 16 app motifs, and samples five puzzles per rating band
  (600–1199, 1200–1699, 1700–2499) per motif.
- Every candidate line is replayed with python-chess; mate motifs must end in mate.
  Each solution is then searched with a host-built Stockfish 19 at depth 12 and kept
  only if the stored move is best or within 80 cp, with mate scores accepted.
- Result: **240 puzzles, 15 per motif, ratings 600–2209, 0 Stockfish failures**.
  Shipped as a 14 KiB gzip seed at `app/src/main/assets/puzzles/gmaster_puzzles.dat`
  with `SEED_MANIFEST.txt` and a CC0 `LICENSE.txt`.
- The full 311 MB Lichess `.zst` was not used: it downloaded at ~10 KB/s here. The 9k
  sample covers every motif and the importer can rebuild a larger set when bandwidth
  allows.

### Implementation

- Domain (`domain/puzzle`): `PuzzleModels.kt` (categories, robust CSV seed parser,
  `PuzzleSession` with legal-move validation, alternative-mate acceptance, stored
  opponent replies, two hints, reveal/reset), `PuzzleProgress.kt` (Elo update against
  puzzle rating, Leitner intervals `[0,1,3,7,14,30,60]` days, streak, recommender,
  stats), `PuzzleCoach.kt` (five voices plus factual explanation of the solution).
- Persistence: Room **v3** adds `puzzle`, `puzzle_attempt`, `puzzle_progress` with
  `MIGRATION_2_3`; `PuzzleRepository` seeds the asset idempotently and writes attempts
  and progress transactionally. DataStore stores `puzzle_rating`.
- ViewModel: `PuzzleViewModel` combines catalogue/attempt/progress/rating into a
  dashboard, drives the play state machine, and records rating and spacing exactly once
  per result.
- UI: replaced the placeholder with a real dashboard (rating, solved, streak, due,
  motif filters, recommendation, per-motif progress, Continue) and player (fixed board,
  objective, move input, hint/retry/solution, coach feedback, result sheet, promotion
  dialog, back handling). Home now shows the solved count and points at Phase 7.

### Fixes found during verification

- APK packaging transparently gunzips assets named `*.gz`; the seed was renamed to
  `gmaster_puzzles.dat` so the gzip stream arrives intact.
- The on-device Stockfish sample initially ran at depth 10 and failed the very-long
  `04nDo` line. Host analysis showed the solution is a mate-in-4 only at depth 14; the
  device test now uses depth 14 / 3 s. The shipped line is correct.
- The v2→v3 migration test insert initially omitted the pre-existing NOT NULL
  `analysisState` column; the fixture now supplies it, and the migration preserves
  `game_record` rows while creating all three puzzle tables.

### Verification

- `:app:testDebugUnitTest`: **142 tests, 0 failures** (was 121). New coverage replays
  every packaged puzzle on the 0x88 engine, checks all 16 categories and unique ids,
  mate endings, solver alternation, session behaviour, rating, spacing, streaks,
  recommender, stats and seed parsing.
- Instrumented: **13 tests, 0 failures** — `ChessBoardTest`, `GMasterDatabaseTest`
  (including v2→v3 migration and puzzle DAO), `StockfishEngineTest`, and
  `PuzzleSeedTest` (packaged seed replay plus Stockfish confirmation per motif).
- Emulator (720×1280, API 35): dashboard loads 240 puzzles; recommendation opens a
  puzzle; hint, wrong-move feedback, solution reveal, retry and a real solve all work;
  a solved puzzle updates the rating/attempt record and the dashboard after relaunch.
- Screenshots: `artifacts/screenshots/phase7-01-dashboard.png`,
  `phase7-02-play.png`, `phase7-03-solved.png`, `phase7-04-categories.png`.
- Version bumped to `0.7.0-phase7` (versionCode 7).

### Scope note

The optional pack-import/update mechanism was deferred. The bundled catalogue is
complete and fully offline; no runtime network use was added.

### GitHub release

- Tagged the verified baseline as `v0.7.0-phase7` and published
  https://github.com/ManyFoldsPaper/GMaster/releases/tag/v0.7.0-phase7.
- Attached an installable signed APK, a complete source archive and SHA-256
  checksums:
  - `GMaster-0.7.0-phase7.apk` — release build (`com.gmaster.app`), signed with
    the local Android debug key for testing. Release-key handling remains Phase 15.
  - `GMaster-0.7.0-phase7-source.zip` — all tracked source at the tag.
  - `SHA256SUMS.txt`.
- Verified the published APK installs and launches on the API 35 emulator. The
  first-launch assessment gate is shown, confirming the release manifest and
  assets load correctly. The Phase 7 UI itself was verified in the debug build;
  both builds share the same code and assets.

## 2026-12-10 — Phase 7b: real-device feedback pass

### Objectives

Address the feedback from the first real-device build without starting Phase 8:
audible UI feedback, a more finished look, five genuinely different coach voices,
a choice of colour against Stockfish, and chess.com-quality piece artwork.

### Implemented

- **Sound effects.** Added `SoundEffects`, a single `SoundPool` with eight generated
  PCM cues in `res/raw` (`tap`, `move`, `capture`, `check`, `success`, `error`,
  `tick`, `start`). The tap cue is a short mechanical click. Navigation, settings
  toggles, board moves, captures, checks, puzzle actions and results are wired to
  the appropriate cue. A new Sound effects section exposes enable, volume and
  haptics; all three preferences persist in DataStore.
- **UI polish.** Reworked Home, Play, Puzzles and Settings around the four existing
  themes: branded top bar, stronger hero card, live strength/puzzle/solved metrics,
  consistent bottom navigation, cleaner cards and spacing. Removed stale phase labels
  from user-facing screens; About now reports the actual version.
- **Player side.** `UserSettings.playerSide` stores White or Black. Play shows a
  side selector, the engine always takes the opposite side, the board opens from
  the player's view and labels follow the choice. This also fixed a real bug: the
  board's `enabled` flag was hardcoded to White, so a Black player could not move,
  and the status row hardcoded “Stockfish to move”.
- **Neural coach voices.** Removed the device `TextToSpeech` implementation. The app
  now ships a compact multi-speaker VITS model (Piper `libritts_r`, int8, 904
  speakers) and runs it through sherpa-onnx v1.12.14 entirely on-device. Each coach
  maps to a different speaker selected by measured median F0 — Tabeen 20 (~242 Hz),
  Matthew 380 (~104 Hz), ManyFolds 200 (~123 Hz), Radit 620 (~164 Hz), Ira 240
  (~173 Hz) — on top of the existing pitch/rate profile. `NeuralCoachVoice` requests
  audio focus, streams to `AudioTrack`, cancels stale utterances by generation and
  reports the status shown in Settings.
- **Piece artwork.** Replaced Unicode glyphs with bundled Staunty SVG/PNG artwork
  rendered at 384 px into `drawable-nodpi`, used by the board, promotion dialog and
  captured-piece strips. Attribution is in Settings/About (CC BY-NC-SA 4.0).
- **Offline packaging.** Added native sherpa/onnxruntime libraries for `arm64-v8a`
  and `x86_64`, kept `model.onnx` uncompressed, and retained the real Stockfish
  engine. No network permission was added.

### Bugs found and fixed

- sherpa-onnx cannot read the espeak-ng data directory from APK assets; it aborts
  with `SIGABRT` after warning that the data must be on external storage. The model
  and tokens load from assets, but `data_dir` must be a real path. `NeuralCoachVoice`
  now extracts the bundled data into `filesDir/espeak-ng-data` once per data version
  before constructing the engine.
- The first packaging of espeak-ng data was 19 MB (all languages). It was trimmed to
  the English subset needed by the English Piper model (1.3 MB), which also cut the
  APK and first-launch extraction time.

### Verification

- `:app:assembleDebug` and `:app:assembleRelease`: **BUILD SUCCESSFUL**, version
  `0.8.0 (8)`.
- `:app:testDebugUnitTest`: **142 tests, 0 failures**.
- `:app:connectedDebugAndroidTest` on API 35 x86_64: **14 tests, 0 failures**.
- Emulator (720×1280, API 35), debug package:
  - Engine log: `Neural voice ready: 904 speakers`; Settings shows
    “Neural voices ready — 5 coach characters”.
  - All five previews generated at 22.05 kHz with distinct speaker ids
    (20, 380, 200, 620, 240); each requested audio focus and played to completion.
  - An in-game Tabeen line generated 80,384 samples (~3.6 s) and played after a real
    Black move.
  - Black vs Stockfish: board flipped, White/Stockfish and Black/you labels correct,
    e7 selected with e5/e6 targets, e5 played, Stockfish replied Nc3, status returned
    to “Black to move”, coach review shown in red for the mistake.
  - White is now the restored default; Tablet Mode is off; theme is Chess.com Default.
  - Screenshots refreshed in `artifacts/screenshots/phase7b-01-home.png` through
    `phase7b-10-moved.png`.

### Scope note

Phase 8 was deliberately not started. The next phase remains blocked on acceptance
of this pass.

### Next phase

Collect user acceptance on the 0.8.0 build, then begin Phase 8 from the roadmap.

### Release

- Tagged `v0.8.0` and published
  https://github.com/ManyFoldsPaper/GMaster/releases/tag/v0.8.0 with:
  - `GMaster-0.8.0.apk` — release build (`com.gmaster.app`), signed with the local
    Android debug key for testing. Verified to install and start the 904-speaker
    voice engine on the API 35 emulator.
  - `GMaster-0.8.0-source.zip` — complete tracked source at the tag.
  - `SHA256SUMS.txt`.
- The release is larger than 0.7.0 because the offline model, espeak-ng data and
  sherpa/onnxruntime native libraries are bundled for both supported ABIs.
