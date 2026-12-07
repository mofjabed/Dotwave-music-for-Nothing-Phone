package app.dotwave.music.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pass-through audio processor: leaves the sound untouched and measures it.
 * Runs inside ExoPlayer, so no microphone or recording permission is needed.
 */
@UnstableApi
class SpectrumProcessor : BaseAudioProcessor() {
    private val n = 1024
    private val hop = 512
    private val window = FloatArray(n) { (0.5 - 0.5 * cos(2 * PI * it / (n - 1))).toFloat() }
    private val ring = FloatArray(n)
    private var filled = 0
    private var sinceHop = 0
    private val re = FloatArray(n)
    private val im = FloatArray(n)
    private val bands = FloatArray(AudioLevels.BANDS)
    private val peak = FloatArray(AudioLevels.BANDS) { 1e-3f }
    private var edges = IntArray(AudioLevels.BANDS + 1)
    private var channels = 2
    private var rate = 44100
    private var float = false

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val enc = inputAudioFormat.encoding
        if (enc != C.ENCODING_PCM_16BIT && enc != C.ENCODING_PCM_FLOAT) return AudioFormat.NOT_SET
        channels = inputAudioFormat.channelCount
        rate = inputAudioFormat.sampleRate
        float = enc == C.ENCODING_PCM_FLOAT
        // Log-spaced bands from 40 Hz to 14 kHz.
        edges = IntArray(AudioLevels.BANDS + 1) { b ->
            val hz = 40.0 * (14000.0 / 40.0).pow(b.toDouble() / AudioLevels.BANDS)
            (hz * n / rate).toInt().coerceIn(1, n / 2 - 1)
        }
        for (b in 1 until edges.size) if (edges[b] <= edges[b - 1]) edges[b] = edges[b - 1] + 1
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val src = inputBuffer.duplicate().order(inputBuffer.order())
        val bytesPerSample = if (float) 4 else 2
        val frames = size / (bytesPerSample * channels)
        for (f in 0 until frames) {
            var sum = 0f
            for (ch in 0 until channels) sum += if (float) src.getFloat() else src.getShort() / 32768f
            ring[(filled) % n] = sum / channels
            filled++
            if (++sinceHop >= hop && filled >= n) { sinceHop = 0; analyse() }
        }
        replaceOutputBuffer(size).put(inputBuffer).flip()
    }

    private fun analyse() {
        val start = filled % n
        for (i in 0 until n) { re[i] = ring[(start + i) % n] * window[i]; im[i] = 0f }
        fft(re, im)
        for (b in 0 until AudioLevels.BANDS) {
            var acc = 0f
            for (k in edges[b] until max(edges[b] + 1, edges[b + 1])) acc = max(acc, sqrt(re[k] * re[k] + im[k] * im[k]))
            // Automatic gain per band: quiet and loud songs both fill the dots. The floor
            // (about -45 dB) keeps silence and hiss from being turned up into light.
            peak[b] = max(acc, peak[b] * 0.996f).coerceAtLeast(1.5f)
            val v = acc / peak[b]
            bands[b] = min(1f, (ln(1f + 6f * v) / ln(7f)))
        }
        AudioLevels.push(bands, hop * 1_000_000_000L / rate)
    }

    override fun onFlush() { filled = 0; sinceHop = 0; AudioLevels.clear() }
    override fun onReset() { onFlush(); peak.fill(1e-3f) }

    private fun fft(x: FloatArray, y: FloatArray) {
        val size = x.size
        var j = 0
        for (i in 1 until size) {
            var bit = size shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) { var t = x[i]; x[i] = x[j]; x[j] = t; t = y[i]; y[i] = y[j]; y[j] = t }
        }
        var len = 2
        while (len <= size) {
            val ang = -2 * PI / len
            val wr = cos(ang).toFloat(); val wi = sin(ang).toFloat()
            var i = 0
            while (i < size) {
                var cr = 1f; var ci = 0f
                for (k in 0 until len / 2) {
                    val a = i + k; val b = a + len / 2
                    val tr = x[b] * cr - y[b] * ci
                    val ti = x[b] * ci + y[b] * cr
                    x[b] = x[a] - tr; y[b] = y[a] - ti
                    x[a] += tr; y[a] += ti
                    val nr = cr * wr - ci * wi; ci = cr * wi + ci * wr; cr = nr
                }
                i += len
            }
            len = len shl 1
        }
    }
}
