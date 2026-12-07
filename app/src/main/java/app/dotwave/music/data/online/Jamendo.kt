package app.dotwave.music.data.online

import app.dotwave.music.model.Source
import app.dotwave.music.model.Track
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.net.URLEncoder

/**
 * Jamendo: Creative Commons music. Needs a free client id from https://devportal.jamendo.com
 * (paste it in Settings → Sources). Downloads only where the licence allows.
 */
class Jamendo(private val clientId: () -> String, private val dataSaver: () -> Boolean = { false }) {
    @Serializable private data class Res(val results: List<T> = emptyList())
    @Serializable private data class T(
        val id: String,
        val name: String = "",
        val duration: Long = 0,
        @SerialName("artist_name") val artist: String = "",
        @SerialName("album_name") val album: String = "",
        val image: String? = null,
        val audio: String = "",
        val audiodownload: String? = null,
        @SerialName("audiodownload_allowed") val downloadAllowed: Boolean = false,
    )

    val enabled: Boolean get() = clientId().isNotBlank()

    private fun map(list: List<T>) = list.filter { it.audio.isNotBlank() }.map {
        Track(
            id = "jamendo:${it.id}",
            title = it.name,
            artist = it.artist,
            album = it.album,
            durationMs = it.duration * 1000,
            artworkUrl = it.image,
            streamUrl = it.audio,
            source = Source.JAMENDO,
            downloadable = it.downloadAllowed && !it.audiodownload.isNullOrBlank(),
        )
    }

    private suspend fun call(params: String): List<Track> {
        if (!enabled) return emptyList()
        val body = Http.get("https://api.jamendo.com/v3.0/tracks/?client_id=${clientId()}&format=json&audioformat=${if (dataSaver()) "mp31" else "mp32"}&$params")
        return map(Http.json.decodeFromString<Res>(body).results)
    }

    suspend fun popular(limit: Int = 30) = call("limit=$limit&order=popularity_week")
    suspend fun search(query: String, limit: Int = 20) =
        call("limit=$limit&search=" + URLEncoder.encode(query, "UTF-8"))
}
