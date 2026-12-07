package app.dotwave.music.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    @Test fun parsesRealGitHubResponse() {
        val u = Updater.parseRelease(res("github-latest-release.json"))!!
        assertTrue(u.versionCode >= 12)
        assertEquals("1.0.${u.versionCode}", u.versionName)
        assertTrue(u.apkUrl, u.apkUrl.endsWith("/Dotwave.apk"))
        assertTrue(u.sizeBytes > 1_000_000)
    }

    @Test fun readsTagFromLatestReleaseRedirect() {
        val loc = "https://github.com/mofjabed/Dotwave-music-for-Nothing-Phone/releases/tag/v1.0.12"
        assertEquals("v1.0.12", Updater.tagFromLocation(loc))
        assertEquals(12, Updater.versionCodeOf("v1.0.12"))
        assertNull(Updater.tagFromLocation("https://github.com/mofjabed/Dotwave-music-for-Nothing-Phone/releases"))
        assertNull(Updater.tagFromLocation(null))
    }

    @Test fun ignoresReleaseWithoutApk() {
        assertNull(Updater.parseRelease("""{"tag_name":"v1.0.99","assets":[]}"""))
        assertNull(Updater.parseRelease("""{"tag_name":"v1.0.99","prerelease":true,"assets":[{"name":"Dotwave.apk","browser_download_url":"x","size":1}]}"""))
    }
}
