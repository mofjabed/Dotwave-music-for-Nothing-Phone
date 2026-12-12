package app.dotwave.music.data.online

import app.dotwave.music.model.Source
import app.dotwave.music.model.Track
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
    @Serializable private data class Pl(
        val id: String,
        @SerialName("playlist_name") val name: String = "",
        val user: U? = null,
        val artwork: Art? = null,
    )

    /** What an Audius link points at: one song, or a playlist / album / artist with its songs. */
    data class Linked(val title: String, val owner: String, val artworkUrl: String?, val tracks: List<Track>, val single: Boolean)

    /** Opens an audius.co link (song, playlist, album or artist page) through the public resolve API. */
    suspend fun resolveLink(link: String): Linked? {
        val (_, body) = Http.getFinal("$BASE/resolve?app_name=$APP&url=" + URLEncoder.encode(link, "UTF-8"))
        return parseResolved(body) { path -> Http.get(BASE + path + (if ('?' in path) "&" else "?") + "app_name=$APP") }
    }

    /** Reads the resolve answer; [fetch] loads a further API path (e.g. "/playlists/x/tracks"). */
    internal suspend fun parseResolved(body: String, fetch: suspend (String) -> String): Linked? {
        val data = Http.json.parseToJsonElement(body).jsonObject["data"] ?: return null
        fun tracksOf(json: String) = map(Http.json.decodeFromString<Res>(json).data)
        return when {
            data is JsonObject && "title" in data -> {
                val t = map(listOf(Http.json.decodeFromJsonElement(T.serializer(), data))).firstOrNull() ?: return null
                Linked(t.title, t.artist, t.artworkUrl, listOf(t), single = true)
            }
            data is JsonObject && "handle" in data -> {
                val id = data["id"]?.jsonPrimitive?.content ?: return null
                val name = data["name"]?.jsonPrimitive?.content.orEmpty()
                val list = tracksOf(fetch("/users/$id/tracks?limit=50"))
                Linked(name, "Artist", list.firstOrNull()?.artworkUrl, list, single = false)
            }
            data is JsonArray && data.isNotEmpty() -> {
                val pl = Http.json.decodeFromJsonElement(Pl.serializer(), data.first())
                val list = tracksOf(fetch("/playlists/${pl.id}/tracks"))
                Linked(pl.name, pl.user?.name.orEmpty(), pl.artwork?.m ?: pl.artwork?.s ?: list.firstOrNull()?.artworkUrl, list, single = false)
            }
            else -> null
        }
    }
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
