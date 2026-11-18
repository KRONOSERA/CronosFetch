package app.cronos.fetch

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import app.cronos.fetch.util.*
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class ScopedStorageTest {
    @Test fun duplicateNamesAndFailuresNeverOverwritePublishedMedia() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val previous = ScopedSettings.tree(context, false)
        ScopedSettings.selectTree(context, false, null)
        try {
            val name = "Cronos-Fetch-storage-test-${UUID.randomUUID()}.mp4"
            val bytes = "Owned synthetic storage fixture".toByteArray()
            fun publish(): String {
                val stage = ScopedDownloads.taskDirectory(context)
                stage.resolve(name).writeBytes(bytes)
                return ScopedDownloads.publish(context, stage, false).getOrThrow().single()
            }
            val first = publish()
            val second = publish()
            assertNotEquals(first, second)
            fun read(uri: String) = context.contentResolver.openInputStream(Uri.parse(uri))!!.use { it.readBytes() }
            assertArrayEquals(bytes, read(first))
            assertArrayEquals(bytes, read(second))
            val stage = ScopedDownloads.taskDirectory(context)
            val source = stage.resolve(name).apply { writeBytes(bytes) }
            ScopedSettings.selectTree(context, false, Uri.parse("content://invalid.cronos.test/tree/unavailable"))
            assertTrue(ScopedDownloads.publish(context, stage, false).isFailure)
            assertArrayEquals(bytes, source.readBytes())
            assertArrayEquals(bytes, read(first))
            assertArrayEquals(bytes, read(second))
        } finally { ScopedSettings.selectTree(context, false, previous.takeIf { it.isNotEmpty() }?.let(Uri::parse)) }
    }
    @Test fun cancellationKeepsThePrivateSourceCopy() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val stage = ScopedDownloads.taskDirectory(context)
        val source = stage.resolve("canceled-test.mp4").apply { writeText("owned fixture") }
        val ticket = CancellationEpoch.snapshot()
        CancellationEpoch.cancel()
        assertTrue(ScopedDownloads.publish(context, stage, false, ticket).isFailure)
        assertEquals("owned fixture", source.readText())
    }
}
