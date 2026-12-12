package app.dotwave.music.data.online

import java.net.URI

/** What Dotwave can do with a pasted or shared link. */
sealed interface LinkResult {
    /** Songs found. [site] is the catalogue's name for the "Found on …" tag. */
    data class Found(val site: String, val url: String, val songs: LinkedSongs) : LinkResult
    /** A service whose songs are protected: Dotwave says so and offers to open the service's app. */
    data class Blocked(val service: String, val url: String, val appPackage: String?) : LinkResult
    data object NeedsJamendoKey : LinkResult
    /** A link to a site Dotwave doesn't read. */
    data class Unsupported(val host: String) : LinkResult
    data class Failed(val message: String) : LinkResult
}

/** Recognises links from free, legal catalogues and turns them into songs. */
class LinkResolver(private val audius: Audius, private val jamendo: Jamendo) {

    enum class Site { AUDIUS, JAMENDO, ARCHIVE, FMA }

    sealed interface Kind {
        data class Supported(val site: Site, val url: String) : Kind
        data class Blocked(val service: String, val url: String, val appPackage: String?) : Kind
        data class Other(val host: String) : Kind
        data object NotALink : Kind
    }

    companion object {
        private val urlInText = Regex("""(?i)\b((?:https?://)?(?:[a-z0-9-]+\.)+[a-z]{2,}(?:/[^\s<>"']*)?)""")

        private val blocked = listOf(
            Triple(listOf("music.youtube.com", "youtube.com", "youtu.be", "youtube-nocookie.com"), "YouTube Music", "com.google.android.apps.youtube.music"),
            Triple(listOf("spotify.com", "spotify.link"), "Spotify", "com.spotify.music"),
            Triple(listOf("soundcloud.com", "on.soundcloud.com"), "SoundCloud", "com.soundcloud.android"),
            Triple(listOf("music.apple.com"), "Apple Music", "com.apple.android.music"),
            Triple(listOf("deezer.com", "deezer.page.link"), "Deezer", "deezer.android.app"),
            Triple(listOf("tidal.com"), "TIDAL", "com.aspiro.tidal"),
            Triple(listOf("music.amazon.com", "amazon.com"), "Amazon Music", "com.amazon.mp3"),
            Triple(listOf("jiosaavn.com", "saavn.com"), "JioSaavn", "com.jio.media.jiobeats"),
            Triple(listOf("gaana.com"), "Gaana", "com.gaana"),
            Triple(listOf("wynk.in"), "Wynk Music", "com.bsbportal.music"),
        )

        private fun hostIs(host: String, domain: String) = host == domain || host.endsWith(".$domain")

        /** Finds the first link in [text] (with or without https://) and says what kind it is. */
        fun classify(text: String): Kind {
            val raw = urlInText.find(text.trim())?.value?.trimEnd('.', ',', ')', ']') ?: return Kind.NotALink
            val url = if (raw.startsWith("http", ignoreCase = true)) raw else "https://$raw"
            val host = runCatching { URI(url).host?.lowercase()?.removePrefix("www.") }.getOrNull() ?: return Kind.NotALink
            blocked.firstOrNull { (domains) -> domains.any { hostIs(host, it) } }?.let { (_, name, pkg) -> return Kind.Blocked(name, url, pkg) }
            val site = when {
                hostIs(host, "audius.co") -> Site.AUDIUS
                hostIs(host, "jamendo.com") -> Site.JAMENDO
                hostIs(host, "archive.org") -> Site.ARCHIVE
                hostIs(host, "freemusicarchive.org") -> Site.FMA
                else -> return Kind.Other(host)
            }
            return Kind.Supported(site, url)
        }

        /** True when [text] is meant as a link (so Search should open it instead of searching for it). */
        fun looksLikeLink(text: String): Boolean {
            val t = text.trim()
            if (t.contains(' ')) return false
            return when (classify(t)) {
                is Kind.Supported, is Kind.Blocked -> true
                is Kind.Other -> t.startsWith("http://", true) || t.startsWith("https://", true)
                Kind.NotALink -> false
            }
        }

        /** Jamendo link → ("track" | "album" | "artist" | "playlist", id). */
        fun jamendoTarget(url: String): Pair<String, String>? {
            val parts = runCatching { URI(url).path }.getOrNull().orEmpty().split('/').filter { it.isNotBlank() }
            // e.g. /track/1884022/name, /en/album/45/name, /list/a45/name (old album links)
            for (i in parts.indices) {
                val p = parts[i].lowercase()
                val next = parts.getOrNull(i + 1) ?: continue
                when (p) {
                    "track", "album", "artist", "playlist" -> if (next.all(Char::isDigit)) return p to next
                    "list" -> if (next.length > 1 && next.drop(1).all(Char::isDigit)) when (next[0]) {
                        'a' -> return "album" to next.drop(1)
                        'p' -> return "playlist" to next.drop(1)
                    }
                }
            }
            return null
        }

        /** archive.org/details/{identifier}[/file] → (identifier, file). */
        fun archiveTarget(url: String): Pair<String, String?>? {
            val parts = runCatching { URI(url).path }.getOrNull().orEmpty().split('/').filter { it.isNotBlank() }
            val i = parts.indexOfFirst { it == "details" || it == "download" }
            val id = parts.getOrNull(i + 1)?.takeIf { i >= 0 } ?: return null
            val file = parts.drop(i + 2).joinToString("/").takeIf { it.isNotBlank() }?.let { java.net.URLDecoder.decode(it, "UTF-8") }
            return id to file
        }
    }

    suspend fun resolve(text: String): LinkResult = when (val k = classify(text)) {
        Kind.NotALink -> LinkResult.Failed("That doesn't look like a link.")
        is Kind.Other -> LinkResult.Unsupported(k.host)
        is Kind.Blocked -> LinkResult.Blocked(k.service, k.url, k.appPackage)
        is Kind.Supported -> try {
            fetch(k) ?: LinkResult.Failed("No songs found at this link.")
        } catch (e: Exception) {
            LinkResult.Failed("Couldn't open this link. Check your internet and try again.")
        }
    }

    private suspend fun fetch(k: Kind.Supported): LinkResult? = when (k.site) {
        Site.AUDIUS -> audius.resolveLink(k.url)?.takeIf { it.tracks.isNotEmpty() }?.let { a ->
            val songs = LinkedSongs(
                a.title, a.owner, a.artworkUrl, a.tracks, a.single,
                licence = if (a.tracks.any { it.downloadable }) "Artist allows download" else null,
            )
            LinkResult.Found("Audius", k.url, songs)
        }
        Site.JAMENDO -> {
            if (!jamendo.enabled) LinkResult.NeedsJamendoKey
            else {
                val (type, id) = jamendoTarget(k.url) ?: return null
                val (name, list) = when (type) {
                    "track" -> "" to jamendo.tracks("id=$id")
                    "album" -> "" to jamendo.tracks("album_id=$id&limit=100")
                    "artist" -> "" to jamendo.tracks("artist_id=$id&limit=50&order=popularity_total")
                    else -> jamendo.playlist(id)
                }
                if (list.isEmpty()) null else {
                    val single = type == "track"
                    val first = list.first()
                    val title = when (type) { "track" -> first.title; "album" -> first.album; "artist" -> first.artist; else -> name }
                    LinkResult.Found("Jamendo", k.url, LinkedSongs(title, if (type == "artist") "Artist" else first.artist, first.artworkUrl, list, single, "Creative Commons"))
                }
            }
        }
        Site.ARCHIVE -> {
            val (id, file) = archiveTarget(k.url) ?: return null
            ArchiveOrg.parse(id, Http.get("https://archive.org/metadata/$id"), file)?.let { LinkResult.Found("Archive.org", k.url, it) }
        }
        Site.FMA -> Fma.parse(Http.get(k.url), k.url)?.let { LinkResult.Found("Free Music Archive", k.url, it) }
    }
}
