package app.cronos.fetch.util

import org.junit.Assert.*
import org.junit.Test

class ConsentTest {
    @Test fun requiresAnExplicitTimestampAndMatchingMajor() {
        assertFalse(hasCurrentConsent(0, -1, 0L))
        assertFalse(hasCurrentConsent(0, 0, 0L))
        assertFalse(hasCurrentConsent(0, 0, -1L))
        assertTrue(hasCurrentConsent(0, 0, 1_700_000_000_000L))
        assertFalse(hasCurrentConsent(1, 0, 1_700_000_000_000L))
        assertFalse(hasCurrentConsent(-1, -1, 1L))
    }
}
