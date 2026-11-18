package app.cronos.fetch.util

import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicLong

internal object CancellationEpoch {
    private val epoch = AtomicLong()
    fun snapshot(): Long = epoch.get()
    fun cancel() { epoch.incrementAndGet() }
    fun isCurrent(ticket: Long): Boolean = ticket == epoch.get()
    fun check(ticket: Long) {
        if (!isCurrent(ticket)) throw CancellationException("Download canceled")
    }
}
