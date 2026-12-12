package app.dotwave.music.data.online

import app.dotwave.music.model.Source
import app.dotwave.music.model.Track
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.net.URLEncoder

/** One song list read from a link, before the UI turns it into a preview. */
data class LinkedSongs(
    val title: String,
    val owner: String,
    val artworkUrl: String?,
    val tracks: List<Track>,
    val single: Boolean,
    /** Plain-words licence ("Creative Commons", "Public domain"), or null when there is none to save under. */
    val licence: String?,
    /** File size per track id, when the site tells us. */
    val sizes: Map<String, Long> = emptyMap(),
)

private fun JsonElement?.text(): String? = when (this) {
    is JsonPrimitive -> content.takeIf { it.isNotBlank() && it != "null" }
    is JsonArray -> firstOrNull().text()
    else -> null
}

private fun JsonElement?.texts(): List<String> = when (this) {
    is JsonPrimitive -> listOfNotNull(text())
    is JsonArray -> mapNotNull { it.text() }
    else -> emptyList()
}

/** "215.3", "3:35" or "1:02:03" → milliseconds. */
internal fun parseLength(s: String?): Long {
    if (s.isNullOrBlank()) return 0
    return if (':' in s) s.split(':').fold(0.0) { acc, p -> acc * 60 + (p.toDoubleOrNull() ?: 0.0) }.times(1000).toLong()
    else ((s.toDoubleOrNull() ?: 0.0) * 1000).toLong()
}

/**
 * Internet Archive (archive.org). Items are free to stream; Dotwave saves files only when the
 * item carries an open licence (Creative Commons / public domain) or is in the Live Music Archive,
 * whose bands allow sharing.
 */
object ArchiveOrg {
    private val preference = listOf("VBR MP3", "MP3", "128KBPS MP3", "64KBPS MP3", "OGG VORBIS", "FLAC")

    fun licenceOf(meta: JsonObject?): String? {
        val url = meta?.get("licenseurl").text().orEmpty().lowercase()
        val collections = meta?.get("collection").texts().map { it.lowercase() }
        return when {
            "publicdomain" in url -> "Public domain"
            "creativecommons.org" in url -> "Creative Commons"
            "etree" in collections -> "Live Music Archive · free to share"
            else -> null
        }
    }

    /** [body] is the answer of archive.org/metadata/{identifier}; [onlyFile] limits it to one file of the item. */
    fun parse(identifier: String, body: String, onlyFile: String? = null): LinkedSongs? {
        val root = Http.json.parseToJsonElement(body).jsonObject
        val meta = root["metadata"] as? JsonObject
        val files = (root["files"] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: return null
        val licence = licenceOf(meta)
        val itemTitle = meta?.get("title").text() ?: identifier
        val creator = meta?.get("creator").text().orEmpty()

        // One entry per song: the same recording comes in several formats; keep the best one.
        val audio = files.filter { f -> f["format"].text()?.uppercase() in preference }
        val best = audio.groupBy { it["name"].text().orEmpty().substringBeforeLast('.') }
            .mapNotNull { (_, fs) -> fs.minByOrNull { preference.indexOf(it["format"].text()!!.uppercase()) } }
            .filter { onlyFile == null || it["name"].text() == onlyFile || it["name"].text()?.substringBeforeLast('.') == onlyFile.substringBeforeLast('.') }
        fun trackNo(f: JsonObject) = f["track"].text()?.substringBefore('/')?.trim()?.toIntOrNull() ?: Int.MAX_VALUE
        val sorted = best.sortedWith(compareBy({ trackNo(it) }, { it["name"].text() }))
        if (sorted.isEmpty()) return null

        val art = "https://archive.org/services/img/$identifier"
        val sizes = HashMap<String, Long>()
        val tracks = sorted.map { f ->
            val name = f["name"].text()!!
            val id = "archive:$identifier/$name"
            f["size"].text()?.toLongOrNull()?.let { sizes[id] = it }
            Track(
                id = id,
                title = f["title"].text() ?: name.substringAfterLast('/').substringBeforeLast('.').replace('_', ' '),
                artist = f["creator"].text() ?: f["artist"].text() ?: creator,
                album = f["album"].text() ?: itemTitle,
                durationMs = parseLength(f["length"].text()),
                artworkUrl = art,
                streamUrl = "https://archive.org/download/$identifier/" + name.split('/').joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") },
                source = Source.ARCHIVE,
                downloadable = licence != null,
            )
        }
        val single = tracks.size == 1
        return LinkedSongs(if (single) tracks[0].title else itemTitle, creator, art, tracks, single, licence, sizes)
    }
}

/**
 * Free Music Archive (freemusicarchive.org): every song there is shared by its artist under an open
 * licence. The site has no public API, so the song data is read from the page's play buttons.
 */
object Fma {
    private val attr = Regex("""data-track-info=(?:"([^"]*)"|'([^']*)')""")

    private fun unescape(s: String) = s.replace("&quot;", "\"").replace("&#039;", "'").replace("&#39;", "'")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")

    fun parse(html: String, pageUrl: String): LinkedSongs? {
        val seen = LinkedHashMap<String, Track>()
        for (m in attr.findAll(html)) {
            val o = runCatching { Http.json.parseToJsonElement(unescape(m.groupValues[1].ifEmpty { m.groupValues[2] })).jsonObject }.getOrNull() ?: continue
            val file = o["fileUrl"].text() ?: o["playbackUrl"].text() ?: continue
            val id = "fma:" + (o["id"].text() ?: file)
            if (id in seen) continue
            seen[id] = Track(
                id = id,
                title = o["title"].text().orEmpty(),
                artist = o["artistName"].text().orEmpty(),
                album = o["albumTitle"].text().orEmpty(),
                durationMs = parseLength(o["duration"].text()),
                artworkUrl = o["image"].text() ?: o["imageUrl"].text(),
                streamUrl = file,
                source = Source.FMA,
                downloadable = true,
            )
        }
        if (seen.isEmpty()) return null
        // A song page lists that song first; other pages (album, artist) are collections.
        val path = pageUrl.substringAfter("freemusicarchive.org", "").substringBefore('?').trim('/').split('/')
        val songPage = path.size >= 4 && path[0] == "music"
        val tracks = if (songPage) listOf(seen.values.first()) else seen.values.toList()
        val title = if (songPage) tracks[0].title else tracks.first().album.ifBlank { path.getOrNull(1)?.replace('_', ' ').orEmpty() }
        return LinkedSongs(title, tracks.first().artist, tracks.first().artworkUrl, tracks, songPage || tracks.size == 1, "Free Music Archive · open licence")
    }
}
