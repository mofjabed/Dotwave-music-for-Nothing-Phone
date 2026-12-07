package app.dotwave.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.dotwave.music.playback.AudioLevels
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.LocalDw
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Holds smoothed band levels; [tick] changes every frame so only the drawing reruns. */
private class Levels {
    val bands = FloatArray(AudioLevels.BANDS)
    val raw = FloatArray(AudioLevels.BANDS)
    /** Slow average per band; the dots react to the music rising above it (the beat). */
    val slow = FloatArray(AudioLevels.BANDS)
    val hit = FloatArray(AudioLevels.BANDS)
    var tick by mutableLongStateOf(0L)
}

/**
 * The song's dot cover, alive: bass swells the red core, the rest of the spectrum lights
 * rings of dots from the centre out. When playback stops the dots settle back to the still cover.
 */
@Composable
fun LiveDotArt(seed: String, playing: Boolean, modifier: Modifier = Modifier, cells: Int = 21, accent: Color = DwRed) {
    val c = LocalDw.current
    val h = remember(seed) { seed.hashCode() }
    val lv = remember { Levels() }

    LaunchedEffect(playing) {
        while (true) {
            withFrameNanos { }
            AudioLevels.read(lv.raw)
            var energy = 0f
            for (b in lv.bands.indices) {
                val target = if (playing) lv.raw[b] else 0f
                val k = if (target > lv.bands[b]) .55f else .14f // fast attack, soft release
                lv.bands[b] += (target - lv.bands[b]) * k
                if (lv.slow[b] == 0f) lv.slow[b] = lv.bands[b] // start from the current level
                lv.slow[b] += (lv.bands[b] - lv.slow[b]) * .05f
                // Beat strength: how far this band jumped above its recent average.
                lv.hit[b] = ((lv.bands[b] - lv.slow[b]) * 3.0f + lv.bands[b] * .22f).coerceIn(0f, 1f)
                energy += lv.bands[b]
            }
            lv.tick++
            if (!playing && energy < .01f) { lv.bands.fill(0f); lv.slow.fill(0f); lv.hit.fill(0f); lv.tick++; break }
        }
    }

    Canvas(modifier) {
        lv.tick // read in draw: redraw each frame without recomposing
        val b = lv.hit
        val n = cells
        val gap = size.minDimension / n
        val r = gap * .36f
        val mid = (n - 1) / 2f
        val f1 = .5f + (abs(h) % 7) / 10f
        val f2 = .2f + (abs(h / 7) % 5) / 10f
        val bass = (b[0] + b[1] + b[2]) / 3f
        val core = mid * (.35f + .13f * bass)
        val dim = c.fg.copy(alpha = .16f)
        for (y in 0 until n) for (x in 0 until n) {
            val d = hypot(x - mid, y - mid)
            if (d > mid + .3f) continue
            val w = sin(x * f1 + y * f2) + cos(y * (f1 + .15f) + h % 3)
            // Each ring listens to one band: low in the middle, high at the edge.
            val band = ((d / (mid + .3f)) * (b.size - 1)).toInt().coerceIn(0, b.size - 1)
            val lvl = b[band]
            // A per-dot threshold makes rings sparkle instead of lighting as solid circles.
            val thr = .3f + .6f * (((x * 73 + y * 151 + h) and 0xff) / 255f)
            // Crisp on/off like Glyph lights, with a short fade at the edge.
            val lit = ((lvl - thr) * 6f).coerceIn(0f, 1f)
            val (col, scale) = when {
                d < core -> accent to (1f + .2f * bass)
                w > .7f -> c.fg to (1f + .18f * lvl)
                else -> lerp(dim, if (band >= b.size - 3) accent else c.fg, lit) to (1f + .22f * lit)
            }
            drawCircle(col, r * scale.coerceAtMost(1.35f), Offset(gap * x + gap / 2, gap * y + gap / 2))
        }
    }
}
