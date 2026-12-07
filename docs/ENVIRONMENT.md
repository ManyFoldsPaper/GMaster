# GMaster — Environment Inspection (Phase 0)

Date: 2026-12-05
Host: Arch Linux, kernel 7.3.6-arch1-1, Wayland + KDE Plasma
Action taken: read-only inspection; only `/home/rayyan/AITOOLS/GMaster` was created.

## Host

| Item | Value |
| --- | --- |
| CPU | 4 logical cores |
| RAM | 7.6 GiB total, ~5.7 GiB available at inspection |
| Disk | `/` 268 G total, 197 G available (23% used) |
| Display | `DISPLAY=:0`, `WAYLAND_DISPLAY=wayland-1` (visible session available) |
| KVM | `/dev/kvm` present, group `kvm`, emulator reports "KVM is installed and usable" |

## Java

| Item | Value |
| --- | --- |
| `JAVA_HOME` (session default) | `/home/rayyan/AITOOLS/.toolchain/jdk-25.0.5.1+2` |
| `java` | Temurin 25.0.5.1+2 LTS |
| JDK 17 | `/home/rayyan/AITOOLS/android/jdk` — Temurin 17.0.21+9 |
| JDK 21 | `/home/rayyan/DroidNix-toolchain/jdk-21.0.13.1+2` (not selected) |

**Decision:** build with JDK 17. Gradle 8.13 starts on JDK 25 but emits restricted-native
warnings; AGP 8.7.3 is validated with JDK 17. Gradle will be pinned with
`org.gradle.java.home=/home/rayyan/AITOOLS/android/jdk` (Phase 1).

## Gradle

- No system `gradle` on `PATH`.
- Cached distribution:
  `/home/rayyan/.gradle/wrapper/dists/gradle-8.13-bin/5xuhj0ry160q40clulazy9h7d/gradle-8.13`
- `gradle --version`: Gradle 8.13, Kotlin 2.0.21, Groovy 3.0.22, launcher JVM 25.
- Cached plugin/library evidence:
  - `com.android.tools.build:gradle:8.7.3`
  - `org.jetbrains.kotlin:kotlin-gradle-plugin:2.0.21`
  - `androidx.compose:compose-bom:2024.12.01`

## Android SDK

Primary SDK: `/home/rayyan/AITOOLS/android/sdk`

```
build-tools/34.0.0
build-tools/35.0.0
platforms/android-35
ndk/27.0.12077973
cmake/
emulator/ (37.2.13.0)
platform-tools/
system-images/android-35/google_apis/x86_64
```

Secondary SDK: `/home/rayyan/android-sdk`

```
cmdline-tools/latest/bin/{sdkmanager,avdmanager,apkanalyzer,...}
build-tools/34.0.0, 35.0.0
platforms/android-35
platform-tools
```

- `aapt2` 2.19-11948202.
- `sdkmanager` 12.0 (warns it understands SDK XML up to v3; still functional).
- **No AVD exists yet** (`~/.android/avd` absent). Create in Phase 1 with the installed
  `avdmanager`, pointing `ANDROID_SDK_ROOT` at the primary SDK.
- The emulator system image is API 35 `google_apis` x86_64 (no Play Store), which is
  sufficient for local testing.

## ADB

- `/home/rayyan/AITOOLS/bin/adb` → platform-tools 37.0.3.
- `adb devices` initially empty; daemon starts on demand.

## Waydroid

| Check | Result |
| --- | --- |
| Binary | absent |
| Package | `extra/waydroid 1.6.3-1` available |
| `/var/lib/waydroid` | absent |
| Kernel `CONFIG_ANDROID_BINDER_IPC` | **not set** |
| Kernel `CONFIG_ANDROID_BINDER_IPC_RUST` | set |
| Kernel `CONFIG_ANDROID_BINDER_DEVICES` | `""` (empty) |
| `binder_linux` module | not found under `/lib/modules` |
| `/dev/binder`, `/dev/binderfs` | absent |

**Conclusion:** Waydroid cannot boot on this kernel as-is. Installing the distro package
does not provide binder. Enabling Waydroid requires a kernel/module change (and likely a
reboot), which is a system-level modification. It was not attempted.

**Testing fallback:** Android Emulator with a visible window. This meets the requirement
for real-time visible interaction (install, launch, navigate, screenshot, logs) without
touching the kernel. If the user approves a kernel change later, Waydroid can be set up;
nothing in GMaster depends on the test host.

## Network and dependencies

- `https://dl.google.com/...` and `https://repo.maven.apache.org/maven2/` reachable at
  inspection time. Used only to fetch build dependencies/source; GMaster runtime must not
  require network.
- No dependencies were installed during Phase 0.

## Existing projects referenced (read-only)

- `/home/rayyan/AITOOLS/android` — prior Android project using AGP 8.7.3, compileSdk 35,
  NDK 27, Rust JNI. Its Gradle cache informed the version choices. Not modified.
- `/home/rayyan/AITOOLS/docs` — general environment docs. Not modified.

## Phase 1 update (2026-12-05)

- **Waydroid installed** via `pkexec pacman -S --needed waydroid`. Package 1.6.3-1.
- Binderfs was mounted successfully; `/dev/binderfs/anbox-binder`,
  `anbox-vndbinder`, `anbox-hwbinder` exist. The running kernel already has the Rust
  binder driver, so no kernel change was needed.
- `waydroid init` downloaded the 847 MB system image from SourceForge at roughly
  10–30 KB/s and did not complete. `/var/lib/waydroid/images` is absent and
  `waydroid status` reports "not initialized". `waydroid-container` is enabled.
- **AVD created manually** because `avdmanager` (from the secondary SDK) rejected the
  primary SDK's system-image package path: `GMaster_API_35` in `~/.android/avd`.
  Config: API 35 google_apis x86_64, 720×1280, 320 dpi, 2 GB RAM, 4 cores.
- **Emulator performance:** the first launch used SwiftShader while RAM was exhausted
  (swap full) and ran at ~1 fps. Restarting with `-gpu host` uses
  `Mesa Intel HD Graphics 4400 (HSW GT2)`; frame times are ~15–50 ms at 720×1280.
  Stop Gradle/Kotlin daemons before emulator use on this 7.6 GiB machine.
- Visible test artifacts: `artifacts/screenshots/` in the project.
- Automated tests: 46 JVM unit tests and 4 instrumented tests (2 Room, 2 Compose board).
- Board rendering: the static position is cached in an `ImageBitmap`; only the moving
  or dragged piece is redrawn. Drag frame time on this emulator dropped from ~48 ms to
  ~28 ms median.

## Phase 3 update (2026-12-06)

- **NDK 27.0.12077973 installed** from the official `android-ndk-r27-linux.zip` after the
  command-line-tools NDK stub failed. Extracted under the project SDK.
- **Stockfish `sf_19` built** for `x86_64` and `arm64-v8a` with that NDK. Binaries are
  about 1.4 MB stripped because the NNUE weights are external.
- **Network:** `nn-1a298aa575a0.nnue` (about 94 MB) is bundled in app assets; the APK is
  about 96 MB. First engine use copies the binary and net to app storage.
- **Emulator:** `GMaster_API_35` boots and runs the real engine. The emulator prints a
  "Serial console disabled. Performance is impacted. To disable, check bootloader"
  notification; it is an emulator/AVD message, not a GMaster or engine fault.
- **Automated tests:** 61 JVM tests pass; 4 real-engine instrumented tests pass; the
  6-game self-play harness runs on-device. Full instrumented Phase 2 tests remain part
  of the suite.
- **Visible checks:** engine replies, thinking/eval/depth UI, undo, two-player mode, and
  all four themes (including the dark Holo theme) were exercised at 720×1280.

## Machine-level risks

1. Only 4 cores / 7.6 GiB RAM: use one engine thread and bounded hash; avoid parallel
   full-game analysis during gameplay.
2. Waydroid blocker (above).
3. Offline TTS data availability is unknown until a device is tested; plan a fallback.
4. The bundled NNUE makes the APK ~96 MB, and the first engine use copies it to app
   storage; this is measured but still a distribution/size trade-off. Physical arm64
   battery and thermal behaviour remain unmeasured.

## Safety confirmation

- Phase 0: no files outside `/home/rayyan/AITOOLS/GMaster` were created or modified.
- Phase 0: no packages installed, removed, or upgraded; no kernel configuration changed.
- Phase 1 (with explicit user approval): installed the `waydroid` package and mounted
  binderfs; enabled `waydroid-container`. No kernel change was made.
- All project files stay inside `/home/rayyan/AITOOLS/GMaster`.
