// Modifications Copyright (c) 2026 KRONOSERA
// 2026-11-22: Move the source to the Scarecrow Kotlin namespace.

package app.kronosera.scarecrow.util

import android.content.Context
import android.os.Process
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDLResponse
import java.io.File

/** Parallel tasks own separate process groups. Legacy probes retain wrapper serialization. */
internal object NativeExecution {
    private val lock = Any()
    fun execute(
        request: YoutubeDLRequest,
        processId: String? = null,
        ticket: Long = CancellationEpoch.snapshot(),
        callback: ((Float, Long, String) -> Unit)? = null,
        directory: File? = null,
        wifiOnly: Boolean = false,
    ): YoutubeDLResponse {
        val gate = BundledEngine.useLock.readLock()
        gate.lock()
        try {
            CancellationEpoch.check(ticket)
            if (ticket < 0L) return TaskProcess.execute(request, ticket, callback, directory, wifiOnly)
            synchronized(lock) {
                CancellationEpoch.check(ticket)
                try {
                    val response = YoutubeDL.getInstance().execute(request, processId) { progress, eta, line ->
                        if (CancellationEpoch.isCurrent(ticket)) callback?.invoke(progress, eta, line)
                    }
                    CancellationEpoch.check(ticket)
                    return response
                } catch (failure: Exception) {
                    CancellationEpoch.check(ticket)
                    throw failure
                }
            }
        } finally { gate.unlock() }
    }

    fun cancel(context: Context) {
        CancellationEpoch.cancel()
        if (EngineReady.isReady()) NativeChildren.stop(context)
    }
}

/** Uses owned descendants rather than interpolating a process identifier into a shell command. */
internal object NativeChildren {
    fun stop(context: Context) {
        val binaries = File(context.applicationInfo.nativeLibraryDir).canonicalFile
        val allowed = setOf("libpython.so", "libffmpeg.so", "libaria2c.so", "libqjs.so")
            .map { File(binaries, it).path }.toSet()
        fun owned(pid: Int): Boolean = runCatching {
            File("/proc/$pid/status").readLines().first { it.startsWith("Uid:") }
                .substringAfter(':').trim().split(Regex("\\s+"))[0].toInt() == Process.myUid()
        }.getOrDefault(false)
        fun executable(pid: Int): String? {
            // aria2c and other children can have a relative argv[0]. Resolve the actual
            // executable first, and retain an absolute-command fallback for restricted procfs.
            val binary = runCatching { File("/proc/$pid/exe").canonicalPath }.getOrNull()
            if (binary != null && binary in allowed) return binary
            return runCatching {
                val command = File("/proc/$pid/cmdline").readText().substringBefore('\u0000')
                File(command).takeIf { it.isAbsolute }?.canonicalPath
            }.getOrNull()
        }
        fun children(task: File): List<Int> = runCatching {
            File(task, "children").readText().trim().split(' ').mapNotNull { it.toIntOrNull() }
        }.getOrDefault(emptyList())
        val discovered = linkedSetOf<Int>()
        File("/proc/self/task").listFiles().orEmpty().forEach { discovered.addAll(children(it)) }
        // Some Android kernels omit the task/children file. /proc status still exposes
        // our own UID's processes; retain a strict parent chain before signaling them.
        val parents = File("/proc").listFiles().orEmpty().mapNotNull { entry ->
            val pid = entry.name.toIntOrNull() ?: return@mapNotNull null
            if (!owned(pid)) return@mapNotNull null
            runCatching {
                val parent = File(entry, "status").readLines().first { it.startsWith("PPid:") }
                    .substringAfter(':').trim().toInt()
                pid to parent
            }.getOrNull()
        }.take(256).toMap()
        repeat(parents.size.coerceAtMost(256)) {
            parents.forEach { (pid, parent) ->
                if (pid != Process.myPid() && (parent == Process.myPid() || parent in discovered)) {
                    discovered.add(pid)
                }
            }
        }
        discovered.toList().asReversed().forEach { pid ->
            if (pid != Process.myPid() && owned(pid) && executable(pid)?.let { it in allowed } == true) {
                runCatching { Process.killProcess(pid) }
            }
        }
    }
}
