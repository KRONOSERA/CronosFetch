package app.cronos.fetch.util

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** All download entry points wait for Python, QuickJS, FFmpeg and aria2 initialization. */
object EngineReady {
    private val initialized = CountDownLatch(1)
    @Volatile private var failure: Throwable? = null

    fun complete(error: Throwable? = null) {
        failure = error
        initialized.countDown()
    }

    fun isReady(): Boolean = initialized.count == 0L && failure == null

    fun await() {
        check(initialized.await(120, TimeUnit.SECONDS)) { "Engine initialization timed out" }
        check(failure == null) { "Engine initialization failed" }
    }
}
