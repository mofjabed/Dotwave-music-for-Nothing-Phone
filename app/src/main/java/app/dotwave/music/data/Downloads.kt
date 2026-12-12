package app.dotwave.music.data

import android.content.Context
import app.dotwave.music.data.db.SavedDao
import app.dotwave.music.data.db.SavedTrack
import app.dotwave.music.data.online.Http
import app.dotwave.music.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File

data class DownloadProgress(val track: Track, val progress: Float)

/** Saves songs for offline listening, but only songs whose licence allows it. */
class Downloads(
    private val context: Context,
    private val dao: SavedDao,
    private val scope: CoroutineScope,
) {
    private val _active = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val active: StateFlow<Map<String, DownloadProgress>> = _active
    private val jobs = HashMap<String, Job>()

    private val dir: File get() = File(context.filesDir, "music").apply { mkdirs() }

    fun storageBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

    fun download(track: Track) {
        if (!track.downloadable || track.localPath != null || jobs.containsKey(track.id)) return
        _active.update { it + (track.id to DownloadProgress(track, 0f)) }
        jobs[track.id] = scope.launch(Dispatchers.IO) {
            val safe = track.id.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val part = File(dir, "$safe.part")
            val out = File(dir, "$safe.${extensionOf(track.streamUrl)}")
            try {
                Http.client.newCall(Request.Builder().url(track.streamUrl).build()).execute().use { r ->
                    if (!r.isSuccessful) error("HTTP ${r.code}")
                    val body = r.body ?: error("empty body")
                    val total = body.contentLength().takeIf { it > 0 } ?: -1L
                    body.byteStream().use { input ->
                        part.outputStream().use { o ->
                            val buf = ByteArray(64 * 1024)
                            var read = 0L
                            while (isActive) {
                                val n = input.read(buf)
                                if (n < 0) break
                                o.write(buf, 0, n)
                                read += n
                                if (total > 0) _active.update { m ->
                                    m + (track.id to DownloadProgress(track, read.toFloat() / total))
                                }
                            }
                        }
                    }
                }
                if (!isActive) { part.delete(); return@launch }
                part.renameTo(out)
                val liked = dao.get(track.id)?.liked ?: false
                dao.upsert(SavedTrack.from(track, liked = liked, localPath = out.absolutePath, size = out.length()))
            } catch (e: Exception) {
                part.delete()
            } finally {
                jobs.remove(track.id)
                _active.update { it - track.id }
            }
        }
    }

    /** Keeps the real file type (archive.org also has Ogg and FLAC); "mp3" when the address doesn't say. */
    private fun extensionOf(url: String): String {
        val ext = url.substringBefore('?').substringAfterLast('/').substringAfterLast('.', "").lowercase()
        return if (ext in setOf("mp3", "ogg", "oga", "opus", "flac", "m4a", "aac", "wav")) ext else "mp3"
    }

    fun cancel(id: String) {
        jobs.remove(id)?.cancel()
        _active.update { it - id }
    }

    suspend fun remove(track: Track) {
        val saved = dao.get(track.id) ?: return
        saved.localPath?.let { File(it).delete() }
        if (saved.liked) dao.upsert(saved.copy(localPath = null, sizeBytes = 0, downloadedAt = 0))
        else dao.delete(track.id)
    }
}
