package app.cronos.fetch.util

import org.junit.Assert.*
import org.junit.Test

class ProcessKeysTest {
    @Test fun untrustedMetadataNeverBecomesShellSyntax() {
        val values = listOf("licensed-video", "https://youtube.com/?v=licensed", "video; unexpected-command", "video\nnext-line", "")
        values.forEach { value ->
            val key = ProcessKeys.from(value)
            assertTrue(ProcessKeys.accepts(key))
            assertEquals(key, ProcessKeys.from(value))
        }
        assertNotEquals(ProcessKeys.from("video-1"), ProcessKeys.from("video-2"))
        assertFalse(ProcessKeys.accepts("id;command"))
        assertFalse(ProcessKeys.accepts(""))
    }
}
