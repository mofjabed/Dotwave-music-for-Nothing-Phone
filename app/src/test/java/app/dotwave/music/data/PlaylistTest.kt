package app.dotwave.music.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.dotwave.music.data.db.DotwaveDb
import app.dotwave.music.data.local.LocalMusic
import app.dotwave.music.data.online.Audius
import app.dotwave.music.data.online.Jamendo
import app.dotwave.music.model.Source
import app.dotwave.music.model.Track
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Playlists: create, add (no duplicates), reorder, remove, rename, delete. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PlaylistTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(ctx, DotwaveDb::class.java).allowMainThreadQueries().build()
    private val repo = MusicRepository(db, LocalMusic(ctx), Audius(), Jamendo({ "" }))
    private fun t(i: Int) = Track(id = "t$i", title = "Song $i", artist = "A", streamUrl = "https://x/$i.mp3", source = Source.AUDIUS, localPath = "/saved/$i.mp3")
    private suspend fun ids(id: Long) = repo.playlistTracks(id).first().map { it.id }

    @After fun close() = db.close()

    @Test fun createAddReorderRemove() = runBlocking {
        val id = repo.createPlaylist("  Gym mode ", listOf(t(1), t(2)))
        assertEquals("Gym mode", repo.playlist(id).first()?.name)
        assertEquals(1, repo.addToPlaylist(id, listOf(t(2), t(3)))) // t2 already there
        assertEquals(listOf("t1", "t2", "t3"), ids(id))
        repo.movePlaylistTrack(id, 2, 0)
        assertEquals(listOf("t3", "t1", "t2"), ids(id))
        repo.removeFromPlaylist(id, 1)
        assertEquals(listOf("t3", "t2"), ids(id))
        val summary = repo.playlists.first().single()
        assertEquals(2, summary.count)
        // Saved without the download path, so a deleted download still streams.
        assertEquals(null, repo.playlistTracks(id).first().first().localPath)
    }

    @Test fun renameAndDelete() = runBlocking {
        val id = repo.createPlaylist("Old", listOf(t(1)))
        repo.renamePlaylist(id, "New")
        assertEquals("New", repo.playlist(id).first()?.name)
        repo.deletePlaylist(id)
        assertEquals(emptyList<Any>(), repo.playlists.first())
        assertEquals(emptyList<String>(), ids(id))
    }
}
