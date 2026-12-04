// Copyright (c) 2026 KRONOSERA. SPDX-License-Identifier: GPL-3.0-or-later
package app.kronosera.scarecrow.util

import android.system.Os
import android.system.OsConstants
import app.kronosera.scarecrow.App
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDLResponse
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/** One kernel process group per transfer. FFmpeg and aria2 inherit that group. */
internal object TaskProcess {
    private val groups = ConcurrentHashMap<Long, Int>()
    private val percent = Regex("""\[download]\s+(\d+(?:\.\d+)?)%""")

    fun stop(ticket: Long) {
        groups[ticket]?.let { pid -> runCatching { Os.kill(-pid, OsConstants.SIGKILL) } }
    }

    fun execute(request: YoutubeDLRequest, ticket: Long, callback: ((Float, Long, String) -> Unit)?, directory: File? = null, wifiOnly: Boolean = false): YoutubeDLResponse {
        val context = App.context
        val bin = File(context.applicationInfo.nativeLibraryDir)
        val python = File(bin, "libpython.so")
        val engine = BundledEngine.path(context)
        val packages = File(context.noBackupFilesDir, "${YoutubeDL.baseName}/packages")
        val home = File(packages, "python/usr")
        val cert = File(home, "etc/tls/cert.pem")
        request.addOption("--no-cache-dir")
        request.addOption("--js-runtimes", "quickjs:${File(bin, "libqjs.so").path}")
        request.addOption("--ffmpeg-location", File(bin, "libffmpeg.so").path)
        if ("libaria2c.so" in request.buildCommand()) request.addOption("--external-downloader-args", "aria2c:--ca-certificate=${cert.path}")
        if (callback != null) request.addOption("--newline")
        val local = directory?.parentFile?.resolve("postprocess/state.json")?.isFile == true
        val handle = if (local) 0 else app.kronosera.scarecrow.transfer.TransferNetwork.permitted(wifiOnly)?.networkHandle
            ?: throw IOException("Waiting for connection")
        val launcher = context.assets.open("transfer_worker.py").bufferedReader().use { it.readText() }
        val args = listOf(python.path, "-c", launcher, android.os.Process.myPid().toString(), handle.toString(),
            engine.path, directory?.absolutePath.orEmpty()) + request.buildCommand()
        val start = android.os.SystemClock.elapsedRealtime()
        val process = ProcessBuilder(args).apply {
            environment().apply {
                put("LD_LIBRARY_PATH", listOf("python", "ffmpeg", "aria2c").joinToString(":") { File(packages, "$it/usr/lib").path })
                put("PYTHONHOME", home.path); put("HOME", home.path); put("SSL_CERT_FILE", cert.path)
                put("PATH", System.getenv("PATH").orEmpty() + ":" + bin.path); put("TMPDIR", context.cacheDir.path)
            }
        }.start()
        val err = StringBuilder()
        val drainError = thread(isDaemon = true, name = "transfer-stderr") {
            runCatching { process.errorStream.bufferedReader().useLines { lines ->
                lines.forEach { err.appendLine(SafeDiagnostics.redact(it).takeLast(4096)); if (err.length > 32768) err.delete(0, err.length - 24576) }
            } }
        }
        try {
            val out = StringBuilder()
            process.inputStream.bufferedReader().use { reader ->
                val pid = reader.readLine()?.toIntOrNull()?.takeIf { it > 1 } ?: run {
                    drainError.join(1500)
                    throw IOException(err.toString().ifBlank { "Worker failed to start" })
                }
                groups[ticket] = pid
                CancellationEpoch.check(ticket)
                reader.forEachLine { line ->
                    CancellationEpoch.check(ticket)
                    if (callback != null) {
                        callback(percent.find(line)?.groupValues?.get(1)?.toFloatOrNull() ?: -1f, -1, line)
                    } else {
                        if (out.length + line.length > 32 * 1024 * 1024) throw IOException("Media metadata is too large")
                        out.appendLine(line)
                    }
                }
            }
            val status = process.waitFor()
            drainError.join()
            CancellationEpoch.check(ticket)
            if (status != 0) throw IOException(err.toString())
            return YoutubeDLResponse(args, status, android.os.SystemClock.elapsedRealtime() - start, out.toString(), err.toString())
        } finally {
            if (runCatching { process.exitValue() }.isFailure) { stop(ticket); process.destroy() }
            groups.remove(ticket)
        }
    }
}
