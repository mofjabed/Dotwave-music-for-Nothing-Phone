package app.dotwave.music.playback

import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class EqBand(val index: Short, val centerHz: Int, val level: Int)
data class EqState(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val minLevel: Int = -1500,
    val maxLevel: Int = 1500,
    val bands: List<EqBand> = emptyList(),
    val presets: List<String> = emptyList(),
)

/** System equalizer attached to the player's audio session. */
object AudioFx {
    private var eq: Equalizer? = null
    private val _state = MutableStateFlow(EqState())
    val state: StateFlow<EqState> = _state

    val presetNames = listOf("Flat", "Bass", "Vocal", "Bright", "Night")

    fun attach(sessionId: Int, enabled: Boolean, bandsCsv: String) {
        release()
        eq = runCatching { Equalizer(0, sessionId) }.getOrNull()
        val e = eq ?: run { _state.value = EqState(); return }
        runCatching {
            val levels = bandsCsv.split(',').mapNotNull { it.trim().toIntOrNull() }
            for (i in 0 until e.numberOfBands) levels.getOrNull(i)?.let { e.setBandLevel(i.toShort(), it.toShort()) }
            e.enabled = enabled
        }
        publish()
    }

    fun release() {
        runCatching { eq?.release() }
        eq = null
    }

    fun setEnabled(on: Boolean) { runCatching { eq?.enabled = on }; publish() }

    fun setBand(index: Short, level: Int) {
        runCatching { eq?.setBandLevel(index, level.toShort()) }
        publish()
    }

    /** Shapes are fractions of the max boost for low → high bands. */
    fun applyPreset(name: String) {
        val e = eq ?: return
        val shape = when (name) {
            "Bass" -> listOf(.8, .5, 0.0, 0.0, .1)
            "Vocal" -> listOf(-.2, 0.0, .5, .4, 0.0)
            "Bright" -> listOf(0.0, 0.0, .1, .5, .8)
            "Night" -> listOf(.3, .2, 0.0, -.2, -.4)
            else -> listOf(0.0, 0.0, 0.0, 0.0, 0.0)
        }
        val max = runCatching { e.bandLevelRange[1].toInt() }.getOrDefault(1500)
        val n = e.numberOfBands.toInt()
        for (i in 0 until n) {
            val pos = if (n == 1) 0.0 else i * (shape.size - 1).toDouble() / (n - 1)
            val lo = shape[pos.toInt()]; val hi = shape[minOf(pos.toInt() + 1, shape.size - 1)]
            val v = lo + (hi - lo) * (pos - pos.toInt())
            runCatching { e.setBandLevel(i.toShort(), (v * max).toInt().toShort()) }
        }
        publish()
    }

    fun bandsCsv(): String = _state.value.bands.joinToString(",") { it.level.toString() }

    private fun publish() {
        val e = eq ?: run { _state.value = EqState(); return }
        _state.value = runCatching {
            val range = e.bandLevelRange
            EqState(
                available = true,
                enabled = e.enabled,
                minLevel = range[0].toInt(),
                maxLevel = range[1].toInt(),
                bands = (0 until e.numberOfBands).map { i ->
                    val s = i.toShort()
                    EqBand(s, e.getCenterFreq(s) / 1000, e.getBandLevel(s).toInt())
                },
                presets = presetNames,
            )
        }.getOrDefault(EqState())
    }
}
