package app.dotwave.music.data.online

import app.dotwave.music.data.online.LinkResolver.Kind
import app.dotwave.music.data.online.LinkResolver.Site
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkResolverTest {
    private fun site(text: String) = (LinkResolver.classify(text) as Kind.Supported).site

    @Test fun recognisesFreeCatalogues() {
        assertEquals(Site.AUDIUS, site("https://audius.co/echopark/signal-lost"))
        assertEquals(Site.AUDIUS, site("audius.co/echopark/signal-lost"))
        assertEquals(Site.JAMENDO, site("Listen: https://www.jamendo.com/track/1884022/morning-static !"))
        assertEquals(Site.ARCHIVE, site("https://archive.org/details/gd1977-05-08"))
        assertEquals(Site.FMA, site("https://freemusicarchive.org/music/Kevin_MacLeod/"))
    }

    @Test fun protectedServicesAreBlocked() {
        val yt = LinkResolver.classify("https://youtu.be/dQw4w9WgXcQ") as Kind.Blocked
        assertEquals("YouTube Music", yt.service)
        assertEquals("com.google.android.apps.youtube.music", yt.appPackage)
        assertEquals("YouTube Music", (LinkResolver.classify("https://music.youtube.com/watch?v=x") as Kind.Blocked).service)
        assertEquals("Spotify", (LinkResolver.classify("https://open.spotify.com/track/abc") as Kind.Blocked).service)
        assertTrue(LinkResolver.classify("https://example.com/song.mp3") is Kind.Other)
        assertEquals(Kind.NotALink, LinkResolver.classify("midnight static"))
    }

    @Test fun lookalikeHostsAreNotTrusted() {
        assertTrue(LinkResolver.classify("https://notaudius.co/x") is Kind.Other)
        assertTrue(LinkResolver.classify("https://audius.co.evil.example/x") is Kind.Other)
    }

    @Test fun jamendoAndArchiveTargets() {
        assertEquals("track" to "1884022", LinkResolver.jamendoTarget("https://www.jamendo.com/track/1884022/morning-static"))
        assertEquals("album" to "45", LinkResolver.jamendoTarget("https://www.jamendo.com/en/album/45/x"))
        assertEquals("album" to "45", LinkResolver.jamendoTarget("https://www.jamendo.com/list/a45/x"))
        assertNull(LinkResolver.jamendoTarget("https://www.jamendo.com/start"))
        assertEquals("paradiso" to null, LinkResolver.archiveTarget("https://archive.org/details/paradiso"))
        assertEquals("paradiso" to "02 Glass River.mp3", LinkResolver.archiveTarget("https://archive.org/details/paradiso/02%20Glass%20River.mp3"))
    }

    @Test fun archiveItemKeepsOneFormatPerSongAndRespectsLicence() {
        val body = """{"metadata":{"title":"Live at Paradiso","creator":["The Lumen Trio"],"collection":["etree","lumen"]},
          "files":[
            {"name":"02 Glass River.flac","format":"Flac","track":"2","title":"Glass River","length":"258.1","size":"30000000"},
            {"name":"02 Glass River.mp3","format":"VBR MP3","track":"2","title":"Glass River","length":"4:18","size":"9000000"},
            {"name":"01 Intro.mp3","format":"VBR MP3","track":"1/12","title":"Intro","length":"72"},
            {"name":"cover.jpg","format":"JPEG"}]}"""
        val s = ArchiveOrg.parse("paradiso", body)!!
        assertEquals(listOf("Intro", "Glass River"), s.tracks.map { it.title })
        assertTrue(s.tracks.all { it.downloadable })
        assertEquals("https://archive.org/download/paradiso/02%20Glass%20River.mp3", s.tracks[1].streamUrl)
        assertEquals(258_000L, s.tracks[1].durationMs)
        assertEquals(9_000_000L, s.sizes[s.tracks[1].id])
        assertFalse(s.single)
        assertEquals("The Lumen Trio", s.tracks[0].artist)

        val noLicence = body.replace("\"etree\",", "")
        val n = ArchiveOrg.parse("paradiso", noLicence)!!
        assertNull(n.licence)
        assertTrue(n.tracks.none { it.downloadable })

        val one = ArchiveOrg.parse("paradiso", body, "02 Glass River.mp3")!!
        assertTrue(one.single)
        assertEquals("Glass River", one.title)
    }

    @Test fun fmaReadsTrackInfoFromThePage() {
        val html = """<div class="play-item" data-track-info="{&quot;id&quot;:77,&quot;title&quot;:&quot;Night Owl&quot;,&quot;artistName&quot;:&quot;Broke For Free&quot;,&quot;fileUrl&quot;:&quot;https://files.freemusicarchive.org/x/night_owl.mp3&quot;}"></div>
            <div data-track-info='{"id":78,"title":"Day Bird","artistName":"Broke For Free","fileUrl":"https://files.freemusicarchive.org/x/day.mp3"}'></div>"""
        val album = Fma.parse(html, "https://freemusicarchive.org/music/Broke_For_Free/Directionless_EP/")!!
        assertEquals(2, album.tracks.size)
        assertFalse(album.single)
        val song = Fma.parse(html, "https://freemusicarchive.org/music/Broke_For_Free/Directionless_EP/Night_Owl/")!!
        assertTrue(song.single)
        assertEquals("Night Owl", song.title)
        assertNotNull(song.tracks[0].streamUrl)
    }

    @Test fun audiusResolveHandlesSongsAndPlaylists() = runBlocking {
        val a = Audius()
        val track = """{"data":{"id":"D7KyD","title":"Signal Lost","duration":222,"user":{"name":"Echo Park"},"is_downloadable":true}}"""
        val one = a.parseResolved(track) { error("no fetch for a song") }!!
        assertTrue(one.single)
        assertTrue(one.tracks[0].downloadable)
        assertEquals("audius:D7KyD", one.tracks[0].id)

        val playlist = """{"data":[{"id":"pl1","playlist_name":"Night Bus","user":{"name":"Mira Vale"}}]}"""
        val tracks = """{"data":[{"id":"a","title":"One","duration":10},{"id":"b","title":"Two","duration":20}]}"""
        var asked = ""
        val pl = a.parseResolved(playlist) { asked = it; tracks }!!
        assertEquals("/playlists/pl1/tracks", asked)
        assertEquals("Night Bus", pl.title)
        assertEquals(2, pl.tracks.size)
        assertFalse(pl.single)
    }

    @Test fun searchOnlyTreatsRealLinksAsLinks() {
        assertTrue(LinkResolver.looksLikeLink("https://audius.co/artist/song"))
        assertTrue(LinkResolver.looksLikeLink("youtu.be/abc"))
        assertTrue(LinkResolver.looksLikeLink("https://example.com/x"))
        assertFalse(LinkResolver.looksLikeLink("song.mp3"))
        assertFalse(LinkResolver.looksLikeLink("daft punk"))
        assertFalse(LinkResolver.looksLikeLink("example.com is cool"))
    }
}
