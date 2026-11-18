package app.cronos.fetch.util

import org.junit.Assert.*
import org.junit.Test

class FilenameTest {
    @Test fun preservesReadableUnicodeAndExtension() {
        assertEquals("فيديو مرخص.mp4", DownloadPolicy.filename("فيديو مرخص.mp4"))
        assertEquals("café.mp4", DownloadPolicy.filename("cafe\u0301.mp4"))
    }
    @Test fun removesTraversalSeparatorsAndControlCharacters() {
        val name = DownloadPolicy.filename("../a\\b:*?\"<>|\n\u202E.mp4")
        assertFalse(name.contains('/'))
        assertFalse(name.contains('\\'))
        assertFalse(name.startsWith('.'))
        assertFalse(name.any { it.isISOControl() || it == '\u202E' })
    }
    @Test fun handlesEmptyAndReservedNames() {
        assertEquals("download", DownloadPolicy.filename(" . "))
        assertEquals("_CON.mp4", DownloadPolicy.filename("CON.mp4"))
        assertEquals("_lpt9", DownloadPolicy.filename("lpt9"))
    }
    @Test fun boundsUtf8BytesAndRetainsExtension() {
        val result = DownloadPolicy.filename("🎥".repeat(500)+".mp4")
        assertTrue(result.toByteArray(Charsets.UTF_8).size <= 230)
        assertTrue(result.endsWith(".mp4"))
        assertFalse(result.contains('\uFFFD'))
        assertEquals(result, DownloadPolicy.filename(result))
    }
}
