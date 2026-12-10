package app.dotwave.music.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetStateTest {
    private fun s(playing: Boolean, pos: Long, dur: Long, at: Long) =
        WidgetState.S("t", "a", playing, false, false, false, "id", null, pos, dur, at)

    @Test fun pausedKeepsSavedPosition() = assertEquals(5_000L, s(false, 5_000, 60_000, 1_000).positionNow(now = 99_000))

    @Test fun playingMovesOnAndStopsAtEnd() {
        assertEquals(8_000L, s(true, 5_000, 60_000, 1_000).positionNow(now = 4_000))
        assertEquals(60_000L, s(true, 5_000, 60_000, 1_000).positionNow(now = 999_000))
    }

    @Test fun timeLabel() {
        assertEquals("0:00", WidgetArt.time(0))
        assertEquals("3:07", WidgetArt.time(187_400))
    }
}
