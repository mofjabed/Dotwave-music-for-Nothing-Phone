package app.dotwave.music.playback

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.dotwave.music.model.Source
import app.dotwave.music.model.Track
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class SessionStoreTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private fun t(i: Int, local: String? = null) =
        Track(id = "t$i", title = "Song $i", artist = "A", streamUrl = "https://x/$i.mp3", source = Source.AUDIUS, localPath = local)

    @Test fun roundTrip() = runBlocking {
        val s = SavedSession(listOf(t(1), t(2), t(3)), index = 1, positionMs = 754_000, shuffle = true, repeat = 2)
        SessionStore.save(ctx, s)
        assertEquals(s, SessionStore.load(ctx))
    }

    @Test fun nothingSavedYet() = runBlocking {
        File(ctx.filesDir, "last_session.json").delete()
        assertNull(SessionStore.load(ctx))
    }

    @Test fun deletedDownloadIsDroppedAndCurrentSongKept() = runBlocking {
        val kept = File(ctx.filesDir, "kept.mp3").apply { writeText("x") }
        val gone = File(ctx.filesDir, "gone.mp3").absolutePath
        SessionStore.save(ctx, SavedSession(listOf(t(1, gone), t(2), t(3, kept.path)), index = 2, positionMs = 5000))
        val s = SessionStore.load(ctx)!!
        assertEquals(listOf("t2", "t3"), s.tracks.map { it.id })
        assertEquals(1, s.index)
        assertEquals(5000, s.positionMs)
    }

    @Test fun currentSongGoneStartsFromTop() = runBlocking {
        val gone = File(ctx.filesDir, "gone2.mp3").absolutePath
        SessionStore.save(ctx, SavedSession(listOf(t(1), t(2, gone), t(3)), index = 1, positionMs = 9000))
        val s = SessionStore.load(ctx)!!
        assertEquals(0, s.index)
        assertEquals(0, s.positionMs)
    }

    @Test fun hugeQueueIsTrimmedAroundCurrentSong() = runBlocking {
        val tracks = (0 until 5000).map { t(it) }
        SessionStore.save(ctx, SavedSession(tracks, index = 4000, positionMs = 1))
        val s = SessionStore.load(ctx)!!
        assertEquals(2000, s.tracks.size)
        assertEquals("t4000", s.tracks[s.index].id)
    }
}
