package app.cronos.fetch.util

import android.content.Context
import android.os.SystemClock
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import java.io.IOException

/** Checks a verified candidate with the packaged Python before replacing the working engine. */
internal object EngineProbe {
    fun verify(context: Context, engine: File) {
        val packages = File(context.noBackupFilesDir, "${YoutubeDL.baseName}/packages")
        val pythonHome = File(packages, "python/usr")
        val binaries = context.applicationInfo.nativeLibraryDir
        val process = ProcessBuilder(
            File(binaries, "libpython.so").absolutePath, engine.absolutePath,
            "--ignore-config", "--no-plugin-dirs", "--no-remote-components", "--version",
        ).redirectErrorStream(true).apply {
            environment().apply {
                put("LD_LIBRARY_PATH", listOf("python", "ffmpeg", "aria2c")
                    .joinToString(":") { File(packages, "$it/usr/lib").absolutePath })
                put("PYTHONHOME", pythonHome.absolutePath)
                put("HOME", pythonHome.absolutePath)
                put("SSL_CERT_FILE", File(pythonHome, "etc/tls/cert.pem").absolutePath)
                put("TMPDIR", context.cacheDir.absolutePath)
                put("PATH", System.getenv("PATH").orEmpty() + ":" + binaries)
            }
        }.start()
        try {
            val deadline = SystemClock.elapsedRealtime() + 90_000L
            var exit: Int? = null
            while (exit == null) {
                exit = try { process.exitValue() } catch (_: IllegalThreadStateException) { null }
                if (exit == null) {
                    if (SystemClock.elapsedRealtime() >= deadline) throw IOException("Engine preflight timed out")
                    Thread.sleep(100)
                }
            }
            val version = process.inputStream.bufferedReader().use { it.readText() }.trim()
            if (exit != 0 || version != BundledEngine.RELEASE) throw IOException("Engine preflight failed")
        } catch (failure: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("Engine preflight interrupted", failure)
        } finally {
            process.destroy()
        }
    }
}
