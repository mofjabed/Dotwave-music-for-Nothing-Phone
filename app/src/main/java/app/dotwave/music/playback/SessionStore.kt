package app.dotwave.music.playback

import android.content.Context
import app.dotwave.music.data.online.Http
import app.dotwave.music.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File

/** The queue, song and position to come back to after Dotwave was closed. */
@Serializable
data class SavedSession(val tracks: List<Track>, val index: Int, val positionMs: Long, val shuffle: Boolean = false, val repeat: Int = 0)

object SessionStore {
    private const val MAX_TRACKS = 2000

    private fun file(context: Context) = File(context.filesDir, "last_session.json")

    suspend fun save(context: Context, s: SavedSession) = withContext(Dispatchers.IO) {
        runCatching {
            // Keep very long queues bounded, centred on the current song.
            val trimmed = if (s.tracks.size <= MAX_TRACKS) s else {
                val from = (s.index - MAX_TRACKS / 2).coerceIn(0, s.tracks.size - MAX_TRACKS)
                s.copy(tracks = s.tracks.subList(from, from + MAX_TRACKS), index = s.index - from)
            }
            val tmp = File(file(context).path + ".tmp")
            tmp.writeText(Http.json.encodeToString(SavedSession.serializer(), trimmed))
            tmp.renameTo(file(context))
        }
    }

    suspend fun load(context: Context): SavedSession? = withContext(Dispatchers.IO) {
        runCatching {
            val f = file(context)
            if (!f.exists()) return@runCatching null
            val s = Http.json.decodeFromString(SavedSession.serializer(), f.readText())
            // Drop saved songs whose files are gone (deleted downloads or phone songs are checked at play time).
            val kept = s.tracks.filter { t -> t.localPath == null || File(t.localPath).exists() }
            if (kept.isEmpty()) null
            else {
                val cur = s.tracks.getOrNull(s.index)
                val idx = kept.indexOfFirst { it.id == cur?.id }
                s.copy(tracks = kept, index = idx.coerceAtLeast(0), positionMs = if (idx >= 0) s.positionMs else 0)
            }
        }.getOrNull()
    }
}
