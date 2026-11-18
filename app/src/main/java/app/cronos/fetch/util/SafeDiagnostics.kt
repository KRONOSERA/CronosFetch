package app.cronos.fetch.util

import android.util.Log

object SafeDiagnostics {
    private val url = Regex("[a-zA-Z][a-zA-Z0-9+.-]*://[^\\s<>\"]+")
    private val header = Regex("(?im)^.*(?:authorization|proxy-authorization|cookie|set-cookie|x-api-key|referer|referrer|user-agent)\\s*[:=].*$")

    fun redact(value: String): String = url.replace(header.replace(value, "[header redacted]"), "[URL redacted]")

    /** Classify a bounded message without returning any of its untrusted text. */
    private fun category(message: String?): String? {
        val bounded = message?.take(16384) ?: return null
        Regex("HTTP\\s*Error\\s*:?\\s*([45][0-9]{2})", RegexOption.IGNORE_CASE)
            .find(bounded)?.groupValues?.get(1)?.let { return "HTTP_$it" }
        val text = bounded.lowercase(java.util.Locale.ROOT)
        return when {
            "certificate_verify_failed" in text || "certificate verify failed" in text -> "TLS_VERIFICATION"
            "name or service not known" in text || "temporary failure in name resolution" in text || "unable to resolve" in text -> "DNS_LOOKUP"
            "timed out" in text || "read timeout" in text -> "NETWORK_TIMEOUT"
            "unsupported url" in text -> "UNSUPPORTED_SOURCE"
            else -> null
        }
    }

    fun error(failure: Throwable): String = redact(buildString {
        append(failure.javaClass.simpleName)
        category(failure.message)?.let { append(" [").append(it).append(']') }
        appendLine()
        failure.stackTrace.take(15).forEach { appendLine(it.toString()) }
    })

    fun report(failure: Throwable) {
        Log.w("CronosFetch", error(failure))
    }
}
