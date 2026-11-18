package app.cronos.fetch.util

import org.junit.Assert.*
import org.junit.Test

class DiagnosticsTest {
    @Test fun removesUrlsAndSensitiveHeaders() {
        val text = "Failed https://youtube.com/watch?v=secret\nAuthorization: Bearer token\nCookie: session=private\nReferer: https://private.invalid/path\nUser-Agent: personal-device"
        val redacted = SafeDiagnostics.redact(text)
        listOf("secret", "token", "session", "private", "personal-device").forEach {
            assertFalse(redacted.contains(it))
        }
    }
    @Test fun reportsNoExceptionOrCauseMessages() {
        val failure = IllegalStateException("https://youtube.com/?secret=1", Exception("Cookie: hidden"))
        val report = SafeDiagnostics.error(failure)
        assertTrue(report.startsWith("IllegalStateException"))
        assertFalse(report.contains("secret"))
        assertFalse(report.contains("hidden"))
    }
    @Test fun redactsUnexpectedSourceFileNamesInStackFrames() {
        val failure = IllegalStateException().apply {
            stackTrace = arrayOf(StackTraceElement("Generated", "parse", "https://example.invalid/file?secret=1", 1))
        }
        assertFalse(SafeDiagnostics.error(failure).contains("secret"))
        assertFalse(SafeDiagnostics.error(failure).contains("https://"))
    }

}
