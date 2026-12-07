# Bundled Stockfish

This directory holds the engine source used by GMaster. It is **not** compiled on the
device at runtime; the app ships prebuilt binaries in `app/src/main/jniLibs`.

| Item | Value |
| --- | --- |
| Engine | Stockfish `sf_19` |
| Source | `Stockfish-sf_19/` (unmodified upstream release) |
| Net | `nn-1a298aa575a0.nnue` (94 MB, Stockfish NNUE evaluation file) |
| License | GPL-3.0-or-later, see `Stockfish-sf_19/Copying.txt` |
| NDK | r27c (`27.0.12077973`) or newer |

## Rebuild

```bash
./engine/build-stockfish.sh x86_64 arm64-v8a
```

The script:

1. puts the NDK LLVM toolchain on `PATH`;
2. runs `make build ARCH=x86-64 COMP=ndk` and `make build ARCH=armv8 COMP=ndk`;
3. strips each binary and copies it to `app/src/main/jniLibs/<abi>/libstockfish.so`;
4. stages the NNUE net, the GPL text and a source archive under
   `app/src/main/assets/engine/`.

The executable is named `libstockfish.so` on purpose. Android 10+ forbids executing
files from the app's writable data directory, but files extracted from the APK into
`nativeLibraryDir` are executable.

## At runtime

`StockfishInstaller` copies the NNUE net from assets to
`filesDir/engine/nn-1a298aa575a0.nnue` on first use. `UciEngine` starts
`nativeLibraryDir/libstockfish.so`, performs the UCI handshake, sets `EvalFile` to the
extracted net, and runs every search on `Dispatchers.IO`. No network access is used.

## Compliance

The complete corresponding source is bundled in the APK at
`assets/engine/source/stockfish-sf_19-source.tar.gz`, the GPL text is at
`assets/engine/GPL-3.0.txt`, and the notice is at
`assets/engine/ENGINE_NOTICE.txt`. GMaster itself is GPL-3.0-or-later.
