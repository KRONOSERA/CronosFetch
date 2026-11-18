package app.cronos.fetch.util

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CancellationException

class CancellationTest {
    @Test fun invalidatesOutstandingWorkButAllowsANewJob() {
        val original = CancellationEpoch.snapshot()
        CancellationEpoch.check(original)
        CancellationEpoch.cancel()
        assertFalse(CancellationEpoch.isCurrent(original))
        try {
            CancellationEpoch.check(original)
            fail("A canceled result was accepted")
        } catch (_: CancellationException) { }
        CancellationEpoch.check(CancellationEpoch.snapshot())
    }
}
