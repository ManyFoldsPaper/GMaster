#!/usr/bin/env bash
# Build the pinned Stockfish source for Android and stage the results in the APK.
#
# Usage:
#   ./engine/build-stockfish.sh [x86_64] [arm64-v8a]
#
# Requires:
#   - Android NDK r27c+ (default: $ANDROID_NDK_HOME or the SDK path below)
#   - make, curl (only for the initial net download), tar
#
# The script is intentionally simple so the exact GPL-covered binary can be rebuilt
# from the bundled source. It does not modify the engine source.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$ROOT/engine/Stockfish-sf_19/src"
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
NDK="${ANDROID_NDK_HOME:-${SDK_ROOT:+$SDK_ROOT/ndk/27.0.12077973}}"
NDK="${NDK:-/home/rayyan/AITOOLS/android/sdk/ndk/27.0.12077973}"
TOOLCHAIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
JNI="$ROOT/app/src/main/jniLibs"
ASSETS="$ROOT/app/src/main/assets/engine"

if [[ ! -x "$TOOLCHAIN/x86_64-linux-android29-clang++" ]]; then
    echo "NDK toolchain not found at $TOOLCHAIN" >&2
    echo "Install NDK r27c+ and/or set ANDROID_NDK_HOME." >&2
    exit 1
fi

export PATH="$TOOLCHAIN:$PATH"

build_abi() {
    local abi="$1"
    local arch="$2"
    echo "==> Building Stockfish for $abi (ARCH=$arch, COMP=ndk)"
    make -C "$SRC" clean >/dev/null 2>&1 || true
    # Keep the NNUE net external: the app passes EvalFile at runtime. Embedding would
    # add ~94 MB to each ABI's executable and duplicate the bundled net.
    make -C "$SRC" -j1 build ARCH="$arch" COMP=ndk \
        EXTRACXXFLAGS="-DNNUE_EMBEDDING_OFF"
    mkdir -p "$JNI/$abi"
    cp "$SRC/stockfish" "$JNI/$abi/libstockfish.so"
    "${TOOLCHAIN}/llvm-strip" --strip-all "$JNI/$abi/libstockfish.so"
    chmod 755 "$JNI/$abi/libstockfish.so"
    echo "    $(du -h "$JNI/$abi/libstockfish.so" | cut -f1) -> $JNI/$abi/libstockfish.so"
}

for abi in "$@"; do
    case "$abi" in
        x86_64) build_abi x86_64 x86-64 ;;
        arm64-v8a) build_abi arm64-v8a armv8 ;;
        *) echo "Unknown ABI: $abi (use x86_64 or arm64-v8a)" >&2; exit 1 ;;
    esac
done

# Stage the NNUE net and the GPL source offer next to the binaries.
mkdir -p "$ASSETS/nnue"
if [[ ! -f "$ASSETS/nnue/nn-1a298aa575a0.nnue" ]]; then
    cp "$SRC/nn-1a298aa575a0.nnue" "$ASSETS/nnue/"
fi
mkdir -p "$ASSETS/source"
# Exclude build outputs and the 94 MB net (bundled separately, not source code).
tar -C "$ROOT/engine" --exclude='Stockfish-sf_19/src/stockfish' \
    --exclude='Stockfish-sf_19/src/*.o' --exclude='Stockfish-sf_19/src/*.nnue' \
    -czf "$ASSETS/source/stockfish-sf_19-source.tar.gz" Stockfish-sf_19
cp "$ROOT/engine/Stockfish-sf_19/Copying.txt" "$ASSETS/GPL-3.0.txt"
echo "==> Staged assets: net, GPL text and source archive"
