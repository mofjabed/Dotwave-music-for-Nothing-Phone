package app.dotwave.music.ui.components

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.core.graphics.drawable.toBitmap
import app.dotwave.music.playback.AudioLevels
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.LocalDw
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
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
    /** 0..1, slow "breathing" of the centre while paused, like a standby light. */
    var breath by mutableFloatStateOf(.5f)
}

/**
 * Loads a song's artwork and shrinks it to [cells]×[cells] colours, one per dot.
 * Returns null when the song has no artwork.
 */
suspend fun loadDotPixels(context: Context, url: String?, cells: Int): IntArray? {
    if (url.isNullOrBlank()) return null
    val req = ImageRequest.Builder(context).data(url).allowHardware(false).size(cells * 4).build()
    val result = context.imageLoader.execute(req) as? SuccessResult ?: return null
    return withContext(Dispatchers.Default) {
        runCatching {
            val small = Bitmap.createScaledBitmap(result.drawable.toBitmap(), cells, cells, true)
            IntArray(cells * cells).also { small.getPixels(it, 0, cells, 0, 0, cells, cells) }
        }.getOrNull()
    }
}

/**
 * The song's cover as a dot matrix, alive with the music, like Glyph lights.
 *
 * Playing: the centre swells with the bass beat and rings of dots flash with the rest of
 * the spectrum, low in the middle, high at the edge. With no sound every dot stays grey:
 * the lights come on only as loud as the music is. Paused: the lights go off and only a
 * faint outline of the cover stays.
 *
 * With [pixels] (from [loadDotPixels]) the dots take the artwork's colours; without, a
 * pattern is drawn from [seed].
 */
@Composable
fun LiveDotArt(
    seed: String, playing: Boolean, modifier: Modifier = Modifier, cells: Int = 21,
    accent: Color = DwRed, pixels: IntArray? = null,
) {
    val c = LocalDw.current
    val h = remember(seed) { seed.hashCode() }
    val lv = remember { Levels() }
    // 1 = lights on, 0 = off. Fades over half a second.
    val power by animateFloatAsState(if (playing) 1f else 0f, tween(550), label = "power")
    val art = pixels?.takeIf { it.size == cells * cells }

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

    // Paused: breathe the centre. Runs on frames (stops when the screen isn't visible)
    // but only redraws about 20 times a second, which is plenty for a 4-second breath.
    LaunchedEffect(playing) {
        if (playing) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (now - last >= 50_000_000L) {
                    last = now
                    val t = (now / 1_000_000L % BREATH_MS).toFloat() / BREATH_MS
                    lv.breath = .5f - .5f * cos(2f * PI.toFloat() * t)
                }
            }
        }
    }

    Canvas(modifier) {
        lv.tick // read in draw: redraw each frame without recomposing
        val pausedCore = .16f + .26f * lv.breath // centre alpha while paused
        val b = lv.hit
        val n = cells
        val gap = size.minDimension / n
        val r = gap * .36f
        val mid = (n - 1) / 2f
        val maxD = if (art != null) hypot(mid, mid) + .3f else mid + .3f
        val f1 = .5f + (abs(h) % 7) / 10f
        val f2 = .2f + (abs(h / 7) % 5) / 10f
        val bass = (b[0] + b[1] + b[2]) / 3f
        // How loud the music is right now (0 = silence). Lights only come on with sound.
        val e = lv.bands
        val bassE = ((e[0] + e[1] + e[2]) / 3f * 1.3f).coerceIn(0f, 1f)
        val core = mid * (.35f + .13f * bass)
        val dim = c.fg.copy(alpha = .16f)
        for (y in 0 until n) for (x in 0 until n) {
            val d = hypot(x - mid, y - mid)
            if (art == null && d > mid + .3f) continue
            // Each ring listens to one band: low in the middle, high at the edge.
            val band = ((d / maxD) * (b.size - 1)).toInt().coerceIn(0, b.size - 1)
            val lvl = b[band]
            val loud = (e[band] * 1.4f).coerceIn(0f, 1f)
            // A per-dot threshold makes rings sparkle instead of lighting as solid circles.
            val thr = .3f + .6f * (((x * 73 + y * 151 + h) and 0xff) / 255f)
            // Crisp on/off like Glyph lights, with a short fade at the edge.
            val lit = ((lvl - thr) * 6f).coerceIn(0f, 1f)
            val col: Color
            val scale: Float
            if (art != null) {
                val px = Color(art[y * n + x]).copy(alpha = 1f)
                val inCore = d < core * .8f
                // Off: every dot plain grey, only the centre keeps a faint touch of the artwork.
                val ghost = if (d < mid * .35f) px.copy(alpha = pausedCore) else dim
                // On: dots rest a little faded and flash to their full colour when lit.
                // On: grey when silent, the artwork's colours come up with the sound and
                // dots flash to full colour on the beat.
                val glow = if (inCore) bassE else loud
                val on = lerp(lerp(dim, lerp(px, c.bg, .3f), glow), px, if (inCore) bass else lit)
                col = lerp(ghost, on, power)
                scale = 1f + (if (inCore) .2f * bass else .24f * lit) * power
            } else {
                val w = sin(x * f1 + y * f2) + cos(y * (f1 + .15f) + h % 3)
                val (onCol, sc) = when {
                    // Every light follows the sound: silent → grey like paused, loud → full.
                    d < core -> lerp(accent.copy(alpha = .16f), accent, maxOf(bassE, bass)) to (1f + .2f * bass)
                    w > .7f -> lerp(dim, c.fg, maxOf(loud, lit)) to (1f + .18f * lvl)
                    else -> lerp(dim, if (band >= b.size - 3) accent else c.fg, lit) to (1f + .22f * lit)
                }
                // Off: all dots plain grey; only the red centre stays, faded.
                val offCol = if (d < mid * .35f) accent.copy(alpha = pausedCore) else dim
                col = lerp(offCol, onCol, power)
                scale = 1f + (sc - 1f) * power
            }
            drawCircle(col, r * scale.coerceAtMost(1.35f), Offset(gap * x + gap / 2, gap * y + gap / 2))
        }
    }
}

private const val BREATH_MS = 4000L
