package app.cronos.fetch.util

import org.junit.Assert.*
import org.junit.Test

class DiagnosticClassificationTest {
    @Test fun reportsHttpStatusWithoutLeakingEngineUrlsOrHeaders() {
        val result = SafeDiagnostics.error(IllegalStateException(
            "Unable to download https://media.w3.org/file?token=private-value: HTTP Error 403: Forbidden\nAuthorization: Bearer private-header",
        ))
        assertTrue(result.contains("[HTTP_403]"))
        assertFalse(result.contains("private-value"))
        assertFalse(result.contains("private-header"))
        assertFalse(result.contains("media.w3.org"))
    }
    @Test fun classifiesDnsTlsAndTimeoutFailuresWithoutTheirMessages() {
        listOf(
            "Name or service not known: secret-host" to "DNS_LOOKUP",
            "certificate verify failed: secret-certificate" to "TLS_VERIFICATION",
            "Connection timed out: secret-address" to "NETWORK_TIMEOUT",
        ).forEach { (message, expected) ->
            val result = SafeDiagnostics.error(IllegalStateException(message))
            assertTrue(result.contains("[$expected]"))
            assertFalse(result.contains("secret-"))
        }
    }
    @Test fun arbitraryEngineMessagesAreNeverEchoed() {
        val result = SafeDiagnostics.error(IllegalStateException("credential-only-secret"))
        assertFalse(result.contains("credential-only-secret"))
        assertFalse(result.contains("HTTP_"))
    }
}
