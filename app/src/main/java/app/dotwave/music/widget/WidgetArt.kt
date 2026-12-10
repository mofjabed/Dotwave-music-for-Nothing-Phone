package app.dotwave.music.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.drawable.toBitmap
import app.dotwave.music.DotwaveApp
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Dot-matrix pictures for the home-screen widget (RemoteViews cannot draw Compose, so these are bitmaps). */
object WidgetArt {
    private const val RED = 0xFFFF4D55.toInt()
    private const val CELLS = 15
    private const val ART_PX = 120

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    @Volatile private var cachedKey: String? = null
    @Volatile private var cached: Bitmap? = null
    @Volatile private var loadingKey: String? = null

    /** The song's cover as dots; until the cover has loaded (or if it has none) a pattern made from the song id. */
    fun art(ctx: Context, s: WidgetState.S): Bitmap {
        val key = (s.id ?: "dotwave") + "|" + s.art
        if (key == cachedKey) cached?.let { return it }
        val fallback = pattern(s.id ?: "dotwave")
        val url = s.art
        if (url == null) {
            cachedKey = key; cached = fallback
        } else if (loadingKey != key) {
            loadingKey = key
            val app = ctx.applicationContext
            runCatching { DotwaveApp.instance.scope }.getOrNull()?.launch {
                val px = try { loadPixels(app, url) } catch (e: Exception) { null }
                cached = px?.let(::fromPixels) ?: fallback
                cachedKey = key
                loadingKey = null
                NowPlayingWidget.updateAll(app)
            }
        }
        return fallback
    }

    private suspend fun loadPixels(ctx: Context, url: String): IntArray? {
        val req = ImageRequest.Builder(ctx).data(url).allowHardware(false).size(CELLS * 4).build()
        val result = ctx.imageLoader.execute(req) as? SuccessResult ?: return null
        return withContext(Dispatchers.Default) {
            val small = Bitmap.createScaledBitmap(result.drawable.toBitmap(), CELLS, CELLS, true)
            IntArray(CELLS * CELLS).also { small.getPixels(it, 0, CELLS, 0, 0, CELLS, CELLS) }
        }
    }

    private inline fun dots(draw: (x: Int, y: Int, d: Float, mid: Float) -> Pair<Int, Float>?): Bitmap {
        val bmp = Bitmap.createBitmap(ART_PX, ART_PX, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val gap = ART_PX / CELLS.toFloat()
        val mid = (CELLS - 1) / 2f
        for (y in 0 until CELLS) for (x in 0 until CELLS) {
            val d = hypot(x - mid, y - mid)
            if (d > mid + .3f) continue
            val (color, scale) = draw(x, y, d, mid) ?: continue
            paint.color = color
            c.drawCircle(gap * x + gap / 2, gap * y + gap / 2, gap * .42f * scale, paint)
        }
        return bmp
    }

    /** Cover pixels → round dot matrix: brighter parts get bigger, whiter dots; the most colourful spots turn red. */
    internal fun fromPixels(px: IntArray): Bitmap {
        var lo = 1f; var hi = 0f
        val lum = FloatArray(px.size) { i ->
            val p = px[i]
            ((.299f * Color.red(p) + .587f * Color.green(p) + .114f * Color.blue(p)) / 255f).also {
                lo = minOf(lo, it); hi = maxOf(hi, it)
            }
        }
        val span = (hi - lo).coerceAtLeast(.15f)
        return dots { x, y, _, _ ->
            val i = y * CELLS + x
            val v = ((lum[i] - lo) / span).coerceIn(0f, 1f)
            val p = px[i]
            val sat = (maxOf(Color.red(p), Color.green(p), Color.blue(p)) - minOf(Color.red(p), Color.green(p), Color.blue(p))) / 255f
            when {
                v > .55f && sat > .55f && Color.red(p) > Color.blue(p) -> RED to (.7f + v * .3f)
                else -> Color.argb((40 + v * 215).toInt(), 255, 255, 255) to (.45f + v * .55f)
            }
        }
    }

    /** Same idea as the app's DotArt: a calm pattern from the song id with a red core. */
    internal fun pattern(seed: String): Bitmap {
        val h = seed.hashCode()
        val f1 = .5f + (abs(h) % 7) / 10f
        val f2 = .2f + (abs(h / 7) % 5) / 10f
        return dots { x, y, d, mid ->
            val w = sin(x * f1 + y * f2) + cos(y * (f1 + .15f) + h % 3)
            when {
                d < mid * .3f -> RED to 1f
                w > .7f -> Color.WHITE to 1f
                else -> 0x29FFFFFF to 1f
            }
        }
    }

    /** A row of dots: played part white, the playhead a bigger red dot, the rest dim. */
    fun progress(fraction: Float, count: Int = 40): Bitmap {
        val gap = 15
        val bmp = Bitmap.createBitmap(gap * count, gap, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val f = fraction.coerceIn(0f, 1f)
        val head = (f * (count - 1)).toInt()
        for (i in 0 until count) {
            val cx = gap * i + gap / 2f
            val cy = gap / 2f
            when {
                i == head -> { paint.color = RED; c.drawCircle(cx, cy, gap * .48f, paint) }
                i < head -> { paint.color = Color.WHITE; c.drawCircle(cx, cy, gap * .24f, paint) }
                else -> { paint.color = 0x40FFFFFF; c.drawCircle(cx, cy, gap * .2f, paint) }
            }
        }
        return bmp
    }

    fun time(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }
}
