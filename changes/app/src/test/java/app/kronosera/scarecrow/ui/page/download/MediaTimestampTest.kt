package app.kronosera.scarecrow.ui.page.download

import org.junit.Assert.*
import org.junit.Test

class MediaTimestampTest {
    @Test fun acceptsSecondsMinutesAndHours() {
        assertEquals(150, parseTimestamp("15:00")!! - parseTimestamp("12:30")!!)
        assertEquals(3723, parseTimestamp("1:02:03"))
        assertEquals(90, parseTimestamp("90"))
    }
    @Test fun rejectsMalformedAndOverflowingInput() {
        listOf("", "-1", "00:60", "1:2:3:4", "999999999:00", ":30", "12:").forEach {
            assertNull(it, parseTimestamp(it))
        }
    }
}
