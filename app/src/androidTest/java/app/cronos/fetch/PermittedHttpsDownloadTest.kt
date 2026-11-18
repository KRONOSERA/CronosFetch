package app.cronos.fetch

import android.content.ContentUris
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.SystemClock
import android.provider.MediaStore
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import app.cronos.fetch.util.*
import java.util.UUID
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in network check; the fixed source is Blender's CC BY 3.0 Big Buck Bunny trailer. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class PermittedHttpsDownloadTest {
    @get:Rule val compose = createEmptyComposeRule()
    @Test(timeout = 900000L) fun acknowledgedHttpsDownloadUsesTheForegroundServiceAndMediaStore() {
        val source = InstrumentationRegistry.getArguments().getString("permittedUrl").orEmpty()
        assumeTrue("Enable the fixed permitted-source network check explicitly", source == "https://media.w3.org/2010/05/bunny/trailer.mp4")
        assertTrue(DownloadPolicy.accepts(source))
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertTrue(context.getSharedPreferences("download_consent_v1", Context.MODE_PRIVATE).edit().clear().commit())
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.onNodeWithText(context.getString(R.string.download_notice_confirm)).performClick()
            assertTrue(DownloadConsent.isAcknowledged())
            EngineReady.await()
            val title = "Cronos-permitted-test-${UUID.randomUUID()}"
            Downloader.clearErrorState()
            Downloader.getInfoAndDownload(source, DownloadUtil.DownloadPreferences(
                extractAudio = false, createThumbnail = false, downloadPlaylist = false,
                downloadSubtitle = false, sponsorBlock = false, aria2c = false,
                embedMetadata = false, embedThumbnail = false, useDownloadArchive = false,
                rateLimit = false, privateMode = false, newTitle = title,
                outputTemplate = DownloadUtil.OUTPUT_TEMPLATE_ID,
            ))
            val deadline = SystemClock.elapsedRealtime() + 750000L
            while (true) {
                if (Downloader.errorState.value !is Downloader.ErrorState.None) {
                    val error = Downloader.errorState.value
                    fail("The permitted download failed (${error.javaClass.simpleName}): " + SafeDiagnostics.redact(error.report))
                }
                if (Downloader.taskState.value.progress == 100f && Downloader.downloaderState.value is Downloader.State.Idle) break
                if (SystemClock.elapsedRealtime() >= deadline) { Downloader.cancelDownload(); fail("The permitted download timed out") }
                Thread.sleep(200)
            }
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.SIZE),
                MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ?", arrayOf("$title%"), null,
            )!!.use { cursor ->
                assertTrue("No published MediaStore output was found", cursor.moveToFirst())
                assertTrue(cursor.getLong(1) > 1000L)
                val uri = ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cursor.getLong(0))
                val extractor = MediaExtractor()
                try {
                    extractor.setDataSource(context, uri, null)
                    val tracks = (0 until extractor.trackCount).map { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty() }
                    assertTrue(tracks.any { it.startsWith("video/") })
                    assertTrue(tracks.any { it.startsWith("audio/") })
                } finally { extractor.release() }
            }
        }
    }
}
