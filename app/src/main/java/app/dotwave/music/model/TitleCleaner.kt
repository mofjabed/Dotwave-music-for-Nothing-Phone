package app.dotwave.music.model

/**
 * Tidies song names read from files on the phone. Many downloaded files have no artist
 * tag and a title like "Kaavish - Piya Dekhan Ko (Official Video) [320kbps].mp3"; this
 * turns that into title "Piya Dekhan Ko", artist "Kaavish".
 */
object TitleCleaner {
    const val UNKNOWN_ARTIST = "Unknown artist"

    private val extension = Regex("""\.(mp3|m4a|aac|flac|wav|ogg|opus|wma|amr)$""", RegexOption.IGNORE_CASE)
    private val junkWords = Regex(
        """official|video|audio|lyrics?|visuali[sz]er|\bhd\b|\bhq\b|\b4k\b|\b\d{3}\s?kbps\b|\bmp3\b|full song|music video|\bmv\b""",
        RegexOption.IGNORE_CASE,
    )
    private val brackets = Regex("""\s*[(\[{]([^)\]}]*)[)\]}]""")
    private val site = Regex("""(?i)\s*[-|]?\s*(www\.)?[a-z0-9-]+\.(com|net|org|in|pk|info|io|me|cc)\b""")
    private val dash = Regex("""\s+[-–—]\s+""")

    fun isUnknown(artist: String?): Boolean =
        artist.isNullOrBlank() || artist.equals("<unknown>", true) || artist.equals(UNKNOWN_ARTIST, true) || artist.equals("unknown", true)

    /** Returns the cleaned (title, artist). */
    fun clean(rawTitle: String?, rawArtist: String?): Pair<String, String> {
        var title = rawTitle.orEmpty().trim().replace(extension, "").replace('_', ' ')
        // Drop bracketed junk like "(Official Video)" or "[320kbps]", keep "(feat. X)" or "(Remix)".
        title = brackets.replace(title) { m -> if (junkWords.containsMatchIn(m.groupValues[1])) "" else m.value }
        title = site.replace(title, "").replace(Regex("""\s{2,}"""), " ").trim().trim('-', '|', '–', '—', ' ')
        var artist = if (isUnknown(rawArtist)) "" else rawArtist!!.trim()
        if (artist.isEmpty()) {
            val parts = title.split(dash, limit = 2)
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank() && parts[0].length <= 40) {
                artist = parts[0].trim(); title = parts[1].trim()
            }
        }
        return title.ifBlank { rawTitle?.trim().orEmpty().ifBlank { "Untitled" } } to artist.ifBlank { UNKNOWN_ARTIST }
    }
}
