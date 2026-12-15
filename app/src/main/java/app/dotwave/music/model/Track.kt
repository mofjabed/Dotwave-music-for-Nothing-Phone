package app.dotwave.music.model

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import kotlinx.serialization.Serializable

/** Where a song comes from. Dotwave is music only: your phone, free legal catalogues, or your downloads. */
enum class Source(val label: String) {
    PHONE("Phone"),
    AUDIUS("Audius"),
    JAMENDO("Jamendo"),
    // Kept so songs saved from a link in v1.0.24–v1.0.26 still show where they came from.
    ARCHIVE("Archive.org"),
    FMA("Free Music Archive"),
}

@Serializable
data class Track(
    /** Stable id, prefixed by source: "phone:123", "audius:abc", "jamendo:42". */
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0,
    val artworkUrl: String? = null,
    /** Where to stream from (content:// for phone files, https:// for online). */
    val streamUrl: String,
    val source: Source,
    /** True only when the catalogue's licence allows saving the file. */
    val downloadable: Boolean = false,
    /** Set when the song is saved on this phone by Dotwave. */
    val localPath: String? = null,
    val genre: String = "",
) {
    val isOffline: Boolean get() = source == Source.PHONE || localPath != null
    val playUri: String get() = localPath?.let { Uri.fromFile(java.io.File(it)).toString() } ?: streamUrl

    fun toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putString(EXTRA_SOURCE, source.name)
            putBoolean(EXTRA_DOWNLOADABLE, downloadable)
            putString(EXTRA_STREAM, streamUrl)
            putString(EXTRA_LOCAL, localPath)
            putString(EXTRA_GENRE, genre)
            putLong(EXTRA_DURATION, durationMs)
        }
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUrl?.let(Uri::parse))
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(playUri)
            .setMediaMetadata(meta)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(playUri)).build())
            .build()
    }

    companion object {
        const val EXTRA_SOURCE = "dw_source"
        const val EXTRA_DOWNLOADABLE = "dw_downloadable"
        const val EXTRA_STREAM = "dw_stream"
        const val EXTRA_LOCAL = "dw_local"
        const val EXTRA_GENRE = "dw_genre"
        const val EXTRA_DURATION = "dw_duration"

        fun fromMediaItem(item: MediaItem): Track {
            val m = item.mediaMetadata
            val e = m.extras
            return Track(
                id = item.mediaId,
                title = m.title?.toString().orEmpty(),
                artist = m.artist?.toString().orEmpty(),
                album = m.albumTitle?.toString().orEmpty(),
                durationMs = e?.getLong(EXTRA_DURATION) ?: 0,
                artworkUrl = m.artworkUri?.toString(),
                streamUrl = e?.getString(EXTRA_STREAM) ?: item.localConfiguration?.uri?.toString().orEmpty(),
                source = e?.getString(EXTRA_SOURCE)?.let { runCatching { Source.valueOf(it) }.getOrNull() } ?: Source.PHONE,
                downloadable = e?.getBoolean(EXTRA_DOWNLOADABLE) ?: false,
                localPath = e?.getString(EXTRA_LOCAL),
                genre = e?.getString(EXTRA_GENRE).orEmpty(),
            )
        }
    }
}

fun Long.formatDuration(): String {
    if (this <= 0) return "0:00"
    val total = this / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
