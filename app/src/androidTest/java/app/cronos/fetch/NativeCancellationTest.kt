package app.cronos.fetch

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.cronos.fetch.util.*
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeCancellationTest {
    @Test(timeout = 240000L) fun cancellationStopsOwnedPythonAndItsNativeChild() {
        EngineReady.await()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val packages = File(context.noBackupFilesDir, "${YoutubeDL.baseName}/packages")
        val home = File(packages, "python/usr")
        val script = "import os,subprocess,sys,time; child=subprocess.Popen([os.path.basename(sys.executable),'-c','import time; time.sleep(300)']); print(child.pid,flush=True); time.sleep(300)"
        val process = ProcessBuilder(File(context.applicationInfo.nativeLibraryDir, "libpython.so").path, "-c", script)
            .redirectErrorStream(true).apply {
                environment()["PATH"] = context.applicationInfo.nativeLibraryDir + ":" + System.getenv("PATH").orEmpty()
                environment()["PYTHONHOME"] = home.path
                environment()["LD_LIBRARY_PATH"] = File(home, "lib").path
            }.start()
        try {
            val child = process.inputStream.bufferedReader().readLine()?.trim()?.toIntOrNull()
            assertNotNull("The native child was not created", child)
            NativeExecution.cancel(context)
            val deadline = android.os.SystemClock.elapsedRealtime() + 10000L
            while (runCatching { process.exitValue() }.isFailure && android.os.SystemClock.elapsedRealtime() < deadline) Thread.sleep(100)
            assertTrue("The parent process survived cancellation", runCatching { process.exitValue() }.isSuccess)
            var childCommand = runCatching { File("/proc/$child/cmdline").readText() }.getOrDefault("")
            while (childCommand.contains("libpython.so") && android.os.SystemClock.elapsedRealtime() < deadline) {
                Thread.sleep(100)
                childCommand = runCatching { File("/proc/$child/cmdline").readText() }.getOrDefault("")
            }
            assertFalse("The native child survived cancellation", childCommand.contains("libpython.so"))
        } finally { process.destroy() }
    }
}
