package app.cronos.fetch

import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.cronos.fetch.util.*
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.Closeable
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.util.UUID
import kotlin.concurrent.thread
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Engine-layer tests use owned loopback fixtures; production source validation remains enforced. */
@RunWith(AndroidJUnit4::class)
class EngineSmokeTest {
    @Test(timeout = 600000L) fun ownedVideoAudioAndPlaylistCompleteWithThePackagedEngine() {
        EngineReady.await()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val work = File(context.cacheDir, "engine-fixtures-${UUID.randomUUID()}").apply { check(mkdirs()) }
        val source = File(work, "owned.mp4")
        val packages = File(context.noBackupFilesDir, "youtubedl-android/packages")
        val generate = ProcessBuilder(
            File(context.applicationInfo.nativeLibraryDir, "libffmpeg.so").path,
            "-nostdin", "-hide_banner", "-loglevel", "error",
            "-f", "lavfi", "-i", "testsrc2=size=160x90:rate=10",
            "-f", "lavfi", "-i", "sine=frequency=440:sample_rate=48000",
            "-t", "2", "-c:v", "mpeg4", "-q:v", "12", "-threads", "1",
            "-c:a", "aac", "-b:a", "32k", "-movflags", "+faststart", source.path,
        ).redirectErrorStream(true).apply {
            environment()["LD_LIBRARY_PATH"] = listOf("ffmpeg", "python", "aria2c")
                .joinToString(":") { File(packages, "$it/usr/lib").path }
        }.start()
        try {
            generate.inputStream.use { it.readBytes() }
            assertEquals("Owned fixture generation failed", 0, generate.waitFor())
        } finally { generate.destroy() }
        val bytes = source.readBytes()
        assertTrue(bytes.size > 1000)
        FixtureServer(bytes).use { server ->
            // This lower-layer test intentionally does not call DownloadUtil: app ingress rejects HTTP and loopback.
            assertFalse(DownloadPolicy.accepts(server.base + "/owned.mp4"))
            fun download(path: String, output: File, template: String, audio: Boolean = false) {
                assertTrue(output.mkdirs())
                val request = YoutubeDLRequest(server.base + path).apply {
                    addOption("--ignore-config")
                    addOption("--no-plugin-dirs")
                    addOption("--no-remote-components")
                    addOption("--no-geo-bypass")
                    addOption("--socket-timeout", "5")
                    addOption("--retries", "1")
                    addOption("--extractor-retries", "1")
                    addOption("--no-mtime")
                    addOption("-P", output.path)
                    addOption("-o", template)
                    if (audio) { addOption("-x"); addOption("--audio-format", "m4a") }
                }
                try { NativeExecution.execute(request, ProcessKeys.from(output.name)) }
                catch (failure: Exception) { throw AssertionError(SafeDiagnostics.error(failure)) }
            }
            val video = File(work, "video")
            download("/owned.mp4", video, "owned-video.%(ext)s")
            val videoFile = video.listFiles().orEmpty().single { it.extension == "mp4" }
            assertArrayEquals(bytes, videoFile.readBytes())
            assertTrue(tracks(videoFile).any { it.startsWith("video/") })
            assertTrue(tracks(videoFile).any { it.startsWith("audio/") })
            val audio = File(work, "audio")
            download("/owned.mp4", audio, "owned-audio.%(ext)s", audio = true)
            val audioFile = audio.listFiles().orEmpty().single { it.extension == "m4a" }
            val audioTracks = tracks(audioFile)
            assertTrue(audioTracks.isNotEmpty())
            assertTrue(audioTracks.all { it.startsWith("audio/") })
            val playlist = File(work, "playlist")
            download("/playlist", playlist, "%(playlist_index)02d.%(ext)s")
            val entries = playlist.listFiles().orEmpty().filter { it.extension == "mp4" }
            assertEquals(2, entries.size)
            entries.forEach { assertArrayEquals(bytes, it.readBytes()) }
        }
    }

    private fun tracks(file: File): List<String> {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(file.path)
            (0 until extractor.trackCount).map { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty() }
        } finally { extractor.release() }
    }

    private class FixtureServer(private val video: ByteArray) : Closeable {
        private val socket = ServerSocket(8765, 4, InetAddress.getByName("127.0.0.1"))
        val base = "http://127.0.0.1:8765"
        @Volatile private var running = true
        private val worker = thread(isDaemon = true, name = "owned-media-fixture") {
            while (running) {
                val connection = runCatching { socket.accept() }.getOrNull() ?: break
                connection.use { client -> runCatching {
                    client.soTimeout = 10000
                    val input = client.getInputStream().bufferedReader()
                    val request = input.readLine().orEmpty().split(' ')
                    while (!input.readLine().isNullOrEmpty()) { }
                    val path = request.getOrNull(1).orEmpty().substringBefore('?')
                    val body = if (path == "/playlist")
                        "<html><title>Owned fixtures</title><body><video controls src='/owned.mp4'></video><video controls src='/second.mp4'></video></body></html>".toByteArray()
                        else video
                    val type = if (path == "/playlist") "text/html" else "video/mp4"
                    val output = client.getOutputStream()
                    output.write("HTTP/1.1 200 OK\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray())
                    if (request.firstOrNull() != "HEAD") output.write(body)
                    output.flush()
                } }
            }
        }
        override fun close() { running = false; socket.close(); worker.join(2000) }
    }
}
