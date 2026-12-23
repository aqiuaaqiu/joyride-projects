package inc.`fun`.joyride

import org.junit.Assert.*
import org.junit.Test

class SessionDurationTest {
    @Test fun defaultIsFifteenMinutes() {
        assertEquals(15, SessionDuration.DEFAULT_MINUTES)
        assertEquals(900_000L, SessionDuration.millis(SessionDuration.DEFAULT_MINUTES))
    }
    @Test fun presetsConvertCorrectly() {
        assertEquals(listOf(10, 15, 30, 60), SessionDuration.presets)
        assertEquals(listOf(600_000L, 900_000L, 1_800_000L, 3_600_000L),
            SessionDuration.presets.map(SessionDuration::millis))
    }
    @Test fun acceptsEveryCustomMinute() {
        for (n in 1..1440) {
            assertEquals(n, SessionDuration.parse(n.toString()))
            assertEquals(n * 60_000L, SessionDuration.millis(n))
        }
        assertEquals(17, SessionDuration.parse(" 017 "))
        assertEquals(86_400_000L, SessionDuration.millis(1440))
    }
    @Test fun invalidValuesAreRejected() {
        for (s in listOf("", " ", "0", "-1", "+2", "0.5", "1e3", "15m", "1 5", "1441", "2147483648", "999999999999")) {
            assertNull(s, SessionDuration.parse(s))
        }
    }
    @Test fun invalidStoredValuesFallBackToFifteen() {
        for (n in listOf(Int.MIN_VALUE, -1, 0, 1441, Int.MAX_VALUE))
            assertEquals(900_000L, SessionDuration.millis(n))
    }
}
