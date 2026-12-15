package app.dotwave.music.data.online

import app.dotwave.music.model.Source
import app.dotwave.music.model.Track
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.net.URLEncoder

/**
 * Audius: free, open music by independent artists. Public API, no key needed.
 * https://docs.audius.org — streaming is allowed for every track; saving the file is
 * only offered when the artist marked the track downloadable.
 */
class Audius {
    @Serializable private data class Res(val data: List<T> = emptyList())
    @Serializable private data class T(
        val id: String,
        val title: String = "",
        val duration: Long = 0,
        val genre: String? = null,
        val user: U? = null,
        val artwork: Art? = null,
        @SerialName("is_downloadable") val isDownloadable: Boolean = false,
        @SerialName("is_streamable") val isStreamable: Boolean = true,
    )
    @Serializable private data class U(val name: String = "")
    @Serializable private data class Art(
        @SerialName("150x150") val s: String? = null,
        @SerialName("480x480") val m: String? = null,
        @SerialName("1000x1000") val l: String? = null,
    )

    private fun map(list: List<T>) = list.filter { it.isStreamable }.map {
        Track(
            id = "audius:${it.id}",
            title = it.title,
            artist = it.user?.name.orEmpty(),
            durationMs = it.duration * 1000,
            artworkUrl = it.artwork?.m ?: it.artwork?.s,
            streamUrl = "$BASE/tracks/${it.id}/stream?app_name=$APP",
            source = Source.AUDIUS,
            downloadable = it.isDownloadable,
            genre = it.genre.orEmpty(),
        )
    }

    suspend fun trending(genre: String? = null, limit: Int = 30): List<Track> {
        val g = genre?.let { "&genre=" + URLEncoder.encode(it, "UTF-8") }.orEmpty()
        val body = Http.get("$BASE/tracks/trending?app_name=$APP&limit=$limit$g")
        return map(Http.json.decodeFromString<Res>(body).data)
    }

    suspend fun search(query: String, limit: Int = 20): List<Track> {
        val q = URLEncoder.encode(query, "UTF-8")
        val body = Http.get("$BASE/tracks/search?app_name=$APP&query=$q&limit=$limit")
        return map(Http.json.decodeFromString<Res>(body).data)
    }

    companion object {
        const val BASE = "https://api.audius.co/v1"
        const val APP = "Dotwave"
        val GENRES = listOf("Lo-Fi", "Electronic", "Hip-Hop/Rap", "Ambient", "Rock", "Jazz", "Pop", "Acoustic")
    }
}
