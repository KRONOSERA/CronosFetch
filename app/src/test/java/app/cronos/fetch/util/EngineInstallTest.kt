package app.cronos.fetch.util

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EngineInstallTest {
    @get:Rule val temporary = TemporaryFolder()
    private val replacement = "verified replacement".toByteArray()
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }

    @Test fun checksumFailureKeepsThePreviousWorkingEngine() {
        val engine = temporary.newFile("yt-dlp").apply { writeText("previous working engine") }
        val previous = engine.readBytes()
        try {
            VerifiedEngineFile.install(engine, "0".repeat(64)) { ByteArrayInputStream(replacement) }
            fail("An invalid resource was installed")
        } catch (_: IOException) { }
        assertArrayEquals(previous, engine.readBytes())
        assertEquals(listOf("yt-dlp"), requireNotNull(engine.parentFile).list()?.sorted())
    }

    @Test fun interruptedCopyKeepsThePreviousWorkingEngine() {
        val engine = temporary.newFile("yt-dlp").apply { writeText("previous working engine") }
        val previous = engine.readBytes()
        try {
            VerifiedEngineFile.install(engine, hash(replacement)) {
                object : InputStream() {
                    override fun read(): Int = throw IOException("Simulated interrupted update")
                }
            }
            fail("An incomplete resource was installed")
        } catch (_: IOException) { }
        assertArrayEquals(previous, engine.readBytes())
        assertEquals(listOf("yt-dlp"), requireNotNull(engine.parentFile).list()?.sorted())
    }

    @Test fun successfulCopyReplacesOnlyAfterVerification() {
        val engine = temporary.newFile("yt-dlp").apply { writeText("previous working engine") }
        VerifiedEngineFile.install(engine, hash(replacement)) { ByteArrayInputStream(replacement) }
        assertArrayEquals(replacement, engine.readBytes())
        assertEquals(hash(replacement), VerifiedEngineFile.sha256(engine))
        assertEquals(listOf("yt-dlp"), requireNotNull(engine.parentFile).list()?.sorted())
    }
    @Test fun incompatibleRuntimeKeepsThePreviousEngine() {
        val engine = temporary.newFile("yt-dlp").apply { writeText("previous working engine") }
        val previous = engine.readBytes()
        try {
            VerifiedEngineFile.install(engine, hash(replacement), validate = { throw IOException("Rejected runtime") }) {
                ByteArrayInputStream(replacement)
            }
            fail("An incompatible engine was installed")
        } catch (_: IOException) { }
        assertArrayEquals(previous, engine.readBytes())
        assertEquals(listOf("yt-dlp"), requireNotNull(engine.parentFile).list()?.sorted())
    }

}
