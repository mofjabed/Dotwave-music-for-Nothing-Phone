package app.dotwave.music.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class SpectrumProcessorTest {
    private val rate = 44100

    @Before fun reset() = AudioLevels.clear()

    private fun tone(hz: Double, seconds: Double, amp: Double = 12000.0): ByteBuffer {
        val frames = (rate * seconds).toInt()
        val buf = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val s = (sin(2 * PI * hz * i / rate) * amp).toInt().toShort()
            buf.putShort(s); buf.putShort(s)
        }
        buf.flip(); return buf
    }

    private fun run(hz: Double, amp: Double = 12000.0): Pair<ByteArray, ByteArray> {
        val p = SpectrumProcessor()
        p.configure(AudioProcessor.AudioFormat(rate, 2, C.ENCODING_PCM_16BIT))
        p.flush()
        val input = tone(hz, 2.0, amp)
        val copy = ByteArray(input.remaining()).also { input.duplicate().get(it) }
        p.queueInput(input)
        val out = p.output
        val outBytes = ByteArray(out.remaining()).also { out.get(it) }
        return copy to outBytes
    }

    @Test fun soundPassesThroughUnchanged() {
        val (inBytes, outBytes) = run(440.0)
        assertArrayEquals(inBytes, outBytes)
    }

    @Test fun bassLightsLowBandsTrebleLightsHighBands() {
        run(60.0)
        Thread.sleep(300) // middle of the analysed audio
        val bass = FloatArray(AudioLevels.BANDS)
        assertTrue(AudioLevels.read(bass))
        assertTrue("bass: ${bass.toList()}", bass.take(3).max() > bass.takeLast(4).max())

        AudioLevels.clear()
        run(9000.0)
        Thread.sleep(300)
        val treble = FloatArray(AudioLevels.BANDS)
        assertTrue(AudioLevels.read(treble))
        assertTrue("treble: ${treble.toList()}", treble.takeLast(4).max() > treble.take(3).max())
    }

    @Test fun nearSilenceStaysDark() {
        run(60.0, amp = 3.0) // about -80 dB: hiss, not music
        Thread.sleep(300)
        val quiet = FloatArray(AudioLevels.BANDS)
        AudioLevels.read(quiet)
        assertTrue("quiet: ${quiet.toList()}", quiet.max() < .1f)
    }

    @Test fun levelsLastAsLongAsTheAudio() {
        run(60.0) // 2 s of audio analysed at once, as ExoPlayer does when filling its buffer
        Thread.sleep(1200)
        assertTrue("still playing after 1.2 s", AudioLevels.read(FloatArray(AudioLevels.BANDS)))
        Thread.sleep(1200)
        assertFalse("silent once the 2 s of audio is over", AudioLevels.read(FloatArray(AudioLevels.BANDS)))
    }

    @Test fun pauseFreezesTimeline() {
        run(60.0)
        AudioLevels.setPlaying(false)
        Thread.sleep(2500) // longer than the queued audio
        AudioLevels.setPlaying(true)
        Thread.sleep(150)
        assertTrue("queued audio still plays after resume", AudioLevels.read(FloatArray(AudioLevels.BANDS)))
    }

    @Test fun silenceAfterSeek() {
        run(60.0)
        Thread.sleep(200)
        AudioLevels.clear()
        val out = FloatArray(AudioLevels.BANDS)
        assertFalse(AudioLevels.read(out))
        assertEquals(0f, out.max(), 0f)
    }
}
