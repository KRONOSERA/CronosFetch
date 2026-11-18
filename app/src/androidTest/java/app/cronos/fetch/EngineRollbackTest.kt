package app.cronos.fetch

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.cronos.fetch.util.*
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import java.io.IOException
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EngineRollbackTest {
    @Test fun rejectedReplacementRetainsAnExecutableCopyOfTheActualEngine() {
        EngineReady.await()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = File(context.noBackupFilesDir, "${YoutubeDL.baseName}/${YoutubeDL.ytdlpDirName}/${YoutubeDL.ytdlpBin}")
        val copy = File(context.cacheDir, "engine-rollback-${UUID.randomUUID()}")
        source.copyTo(copy)
        val before = VerifiedEngineFile.sha256(copy)
        EngineProbe.verify(context, copy)
        try {
            VerifiedEngineFile.install(copy, "0".repeat(64)) { "invalid candidate".byteInputStream() }
            fail("A rejected engine replaced the working copy")
        } catch (_: IOException) { }
        assertEquals(before, VerifiedEngineFile.sha256(copy))
        EngineProbe.verify(context, copy)
        assertEquals(before, VerifiedEngineFile.sha256(source))
    }
    @Test fun thePackagedQuickJsEvaluatesAnExpression() {
        EngineReady.await()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val process = ProcessBuilder(File(context.applicationInfo.nativeLibraryDir, "libqjs.so").path,
            "-e", "console.log(1 + 1)").redirectErrorStream(true).apply {
            environment()["LD_LIBRARY_PATH"] = context.applicationInfo.nativeLibraryDir
        }.start()
        try {
            val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
            assertEquals(0, process.waitFor())
            assertEquals("2", output)
        } finally { process.destroy() }
    }

}
