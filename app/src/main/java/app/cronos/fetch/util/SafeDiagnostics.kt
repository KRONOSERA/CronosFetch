package app.cronos.fetch.util

import android.util.Log

object SafeDiagnostics {
    private val url = Regex("[a-zA-Z][a-zA-Z0-9+.-]*://[^\\s<>\"]+")
    private val header = Regex("(?im)^.*(?:authorization|proxy-authorization|cookie|set-cookie|x-api-key|referer|referrer|user-agent)\\s*[:=].*$")

    fun redact(value: String): String = url.replace(header.replace(value, "[header redacted]"), "[URL redacted]")

    fun error(failure: Throwable): String = redact(buildString {
        appendLine(failure.javaClass.simpleName)
        failure.stackTrace.take(15).forEach { appendLine(it.toString()) }
    })

    fun report(failure: Throwable) {
        Log.w("CronosFetch", error(failure))
    }
}
