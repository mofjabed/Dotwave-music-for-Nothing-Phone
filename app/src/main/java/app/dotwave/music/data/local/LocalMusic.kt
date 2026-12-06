package app.dotwave.music.data.local

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import app.dotwave.music.model.Source
import app.dotwave.music.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads the music files on the phone through MediaStore. Needs READ_MEDIA_AUDIO. */
class LocalMusic(private val context: Context) {

    suspend fun scan(): List<Track> = withContext(Dispatchers.IO) {
        val out = ArrayList<Track>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 30000"
        runCatching {
            context.contentResolver.query(collection, projection, selection, null, "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")
        }.getOrNull()?.use { c ->
            val idC = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val tC = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val arC = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val alC = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val aidC = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val dC = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            while (c.moveToNext()) {
                val id = c.getLong(idC)
                val albumId = c.getLong(aidC)
                val uri = ContentUris.withAppendedId(collection, id)
                val art = ContentUris.withAppendedId(ALBUM_ART, albumId)
                val artist = c.getString(arC).orEmpty().let { if (it == "<unknown>") "Unknown artist" else it }
                out += Track(
                    id = "phone:$id",
                    title = c.getString(tC).orEmpty().ifBlank { "Untitled" },
                    artist = artist,
                    album = c.getString(alC).orEmpty(),
                    durationMs = c.getLong(dC),
                    artworkUrl = art.toString(),
                    streamUrl = uri.toString(),
                    source = Source.PHONE,
                    downloadable = false,
                )
            }
        }
        out
    }

    companion object {
        private val ALBUM_ART = android.net.Uri.parse("content://media/external/audio/albumart")
    }
}
