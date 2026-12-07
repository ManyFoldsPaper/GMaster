package com.gmaster.app.data.engine

import android.content.Context
import android.os.Build
import java.io.File

/** Paths to the executable engine and its neural network after installation. */
data class EngineFiles(val binary: File, val net: File)

/**
 * Locates the Stockfish executable that Android extracted from the APK's native
 * library directory and copies the NNUE net into app storage.
 *
 * The executable is shipped as `libstockfish.so` inside `jniLibs` because Android 10+
 * forbids executing files from the app's writable data directory. Files in
 * `nativeLibraryDir` are installed by the package manager with execute permission.
 * Nothing is downloaded at runtime: the app stays fully offline.
 */
class StockfishInstaller(private val context: Context) {

    private val engineDir: File
        get() = File(context.filesDir, "engine").apply { mkdirs() }

    private val stamp: File
        get() = File(engineDir, "installed.stamp")

    fun installedFiles(): EngineFiles = EngineFiles(
        binary = File(context.applicationInfo.nativeLibraryDir, "libstockfish.so"),
        net = File(engineDir, NET_NAME),
    )

    fun isInstalled(): Boolean {
        val files = installedFiles()
        return stamp.isFile &&
            files.binary.isFile && files.binary.length() > 100_000L &&
            files.net.isFile && files.net.length() > 1_000_000L
    }

    /**
     * Copies the net if needed. Returns a human-readable stage for the UI so a long
     * first install is not a silent freeze.
     */
    suspend fun install(onProgress: (String) -> Unit = {}): EngineFiles {
        val files = installedFiles()
        if (!files.binary.isFile || files.binary.length() <= 100_000L) {
            throw IllegalStateException(
                "Stockfish is missing from this build (ABI ${supportedAbi()}). " +
                    "Reinstall the app.",
            )
        }
        if (!files.binary.canExecute()) {
            // Normally already executable; harmless if the filesystem refuses.
            files.binary.setExecutable(true, false)
        }
        if (isInstalled()) return files

        stamp.delete()
        if (!files.net.isFile || files.net.length() <= 1_000_000L) {
            onProgress("Installing neural network (${NET_NAME})…")
            copyAsset("engine/nnue/$NET_NAME", files.net)
        }
        stamp.writeText("${supportedAbi()}\n${files.net.length()}\n")
        onProgress("Starting engine…")
        return files
    }

    private fun copyAsset(assetPath: String, target: File) {
        target.parentFile?.mkdirs()
        context.assets.open(assetPath).use { input ->
            target.outputStream().use { output -> input.copyTo(output, DEFAULT_BUFFER_SIZE * 8) }
        }
    }

    private fun supportedAbi(): String {
        val abis = Build.SUPPORTED_ABIS.toList()
        return when {
            abis.contains("x86_64") -> "x86_64"
            abis.contains("arm64-v8a") -> "arm64-v8a"
            else -> abis.firstOrNull() ?: "unknown"
        }
    }

    companion object {
        const val NET_NAME = "nn-1a298aa575a0.nnue"
    }
}
