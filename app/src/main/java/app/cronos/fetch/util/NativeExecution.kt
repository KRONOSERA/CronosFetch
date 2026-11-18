package app.cronos.fetch.util

import android.content.Context
import android.os.Process
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDLResponse
import java.io.File

/** Serialize native jobs and discard results belonging to a canceled job. */
internal object NativeExecution {
    private val lock = Any()
    fun execute(
        request: YoutubeDLRequest,
        processId: String? = null,
        ticket: Long = CancellationEpoch.snapshot(),
        callback: ((Float, Long, String) -> Unit)? = null,
    ): YoutubeDLResponse {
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
        fun executable(pid: Int): String? = runCatching {
            val command = File("/proc/$pid/cmdline").readText().substringBefore('\u0000')
            File(command).canonicalPath
        }.getOrNull()
        fun children(task: File): List<Int> = runCatching {
            File(task, "children").readText().trim().split(' ').mapNotNull { it.toIntOrNull() }
        }.getOrDefault(emptyList())
        val discovered = linkedSetOf<Int>()
        File("/proc/self/task").listFiles().orEmpty().forEach { discovered.addAll(children(it)) }
        val pending = ArrayDeque(discovered)
        while (pending.isNotEmpty() && discovered.size < 256) {
            val pid = pending.removeFirst()
            if (!owned(pid)) continue
            File("/proc/$pid/task").listFiles().orEmpty().forEach { task ->
                children(task).forEach { if (discovered.add(it)) pending.add(it) }
            }
        }
        discovered.toList().asReversed().forEach { pid ->
            if (pid != Process.myPid() && owned(pid) && executable(pid)?.let { it in allowed } == true) {
                runCatching { Process.killProcess(pid) }
            }
        }
    }
}
