package app.dotwave.music.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TitleCleanerTest {
    private fun c(t: String, a: String? = null) = TitleCleaner.clean(t, a)

    @Test fun splitsArtistFromTitle() =
        assertEquals("Piya Dekhan Ko" to "Kaavish", c("Kaavish - Piya Dekhan Ko (Official Video) [320kbps].mp3", "<unknown>"))

    @Test fun keepsTaggedArtist() =
        assertEquals("Faded - Remix" to "Alan Walker", c("Faded - Remix", "Alan Walker"))

    @Test fun keepsUsefulBrackets() =
        assertEquals("Opaline (feat. Dotlights)" to "Almøst Silent", c("Almøst Silent – Opaline (feat. Dotlights) (Lyrics)", ""))

    @Test fun dropsWebsiteAndUnderscores() =
        assertEquals("Tum Hi Ho" to "Arijit Singh", c("Arijit_Singh_-_Tum_Hi_Ho_-_SongsPk.com", null))

    @Test fun noDashStaysUnknown() =
        assertEquals("On My Way" to "Unknown artist", c("On My Way (HD)", "<unknown>"))
}
