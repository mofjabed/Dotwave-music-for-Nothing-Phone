package app.dotwave.music.data.online

import kotlinx.serialization.Serializable
import java.net.URLEncoder

data class LyricLine(val timeMs: Long, val text: String)
data class Lyrics(val synced: List<LyricLine>, val plain: String?)

/** LRCLIB: free, open lyrics database (https://lrclib.net). No key needed. */
class LyricsApi {
    @Serializable private data class R(val syncedLyrics: String? = null, val plainLyrics: String? = null, val duration: Double = 0.0)

    suspend fun find(title: String, artist: String, durationMs: Long): Lyrics? {
        val q = "track_name=" + URLEncoder.encode(title, "UTF-8") + "&artist_name=" + URLEncoder.encode(artist, "UTF-8")
        val list = Http.json.decodeFromString<List<R>>(Http.get("https://lrclib.net/api/search?$q"))
        if (list.isEmpty()) return null
        val target = durationMs / 1000.0
        val best = list.sortedWith(compareBy<R> { it.syncedLyrics == null }.thenBy { kotlin.math.abs(it.duration - target) }).first()
        return Lyrics(parse(best.syncedLyrics), best.plainLyrics)
    }

    private fun parse(lrc: String?): List<LyricLine> {
        if (lrc.isNullOrBlank()) return emptyList()
        val re = Regex("""\[(\d+):(\d+)(?:[.:](\d+))?]""")
        return lrc.lines().flatMap { line ->
            val text = line.replace(re, "").trim()
            re.findAll(line).map { m ->
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3].let { if (it.isEmpty()) 0 else it.padEnd(3, '0').take(3).toLong() }
                LyricLine(min * 60_000 + sec * 1000 + frac, text)
            }.toList()
        }.sortedBy { it.timeMs }
    }
}
