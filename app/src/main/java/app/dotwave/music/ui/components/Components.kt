package app.dotwave.music.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dotwave.music.R
import app.dotwave.music.model.Track
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw
import coil.compose.SubcomposeAsyncImage
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Frosted-glass surface: soft gradient, hairline border. */
@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(24.dp)): Modifier {
    val c = LocalDw.current
    return this
        .clip(shape)
        .background(Brush.linearGradient(listOf(c.glassTop, c.glassBottom)), shape)
        .border(1.dp, c.glassBorder, shape)
}

/** Screen background: ink/paper, a soft red glow and slow dotted rings. */
@Composable
fun DwBackground(modifier: Modifier = Modifier, glow: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    val c = LocalDw.current
    val spin = rememberInfiniteTransition(label = "ring")
    val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(80_000, easing = LinearEasing)), label = "a")
    Box(modifier.fillMaxSize().background(c.bg)) {
        if (glow) Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                Brush.radialGradient(listOf(DwRed.copy(alpha = if (c.dark) .42f else .22f), Color.Transparent), center = Offset(size.width * .1f, size.height * .3f), radius = size.width * .8f),
                radius = size.width * .8f, center = Offset(size.width * .1f, size.height * .3f),
            )
        }
        Canvas(Modifier.align(Alignment.TopEnd).offset(x = 180.dp, y = (-170).dp).size(440.dp).rotate(angle)) {
            val r = size.minDimension / 2 - 2.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 7.dp.toPx()))
            drawCircle(DwRedSoft40(c.dark), r, style = Stroke(2.dp.toPx(), pathEffect = dash))
            drawCircle(c.fg.copy(alpha = .12f), r - 52.dp.toPx(), style = Stroke(2.dp.toPx(), pathEffect = dash))
        }
        content()
    }
}

private fun DwRedSoft40(dark: Boolean) = if (dark) Color(0x6BFF4D55) else Color(0x61D71921)


private val MARK = listOf(
    floatArrayOf(33.28f, 81.89f, 10.11f, -1f), floatArrayOf(41.7f, 75.99f, 3.03f, 1f), floatArrayOf(41.7f, 69.25f, 3.03f, 1f),
    floatArrayOf(41.7f, 62.5f, 3.03f, 1f), floatArrayOf(41.7f, 55.76f, 3.03f, 1f), floatArrayOf(41.7f, 49.02f, 3.03f, 1f),
    floatArrayOf(41.7f, 42.28f, 3.03f, 1f), floatArrayOf(41.7f, 35.54f, 3.03f, 1f), floatArrayOf(48.03f, 27.96f, 3.03f, 1f),
    floatArrayOf(53.31f, 33.9f, 3.03f, 1f), floatArrayOf(54.01f, 41.82f, 3.03f, 1f), floatArrayOf(49.83f, 48.59f, 3.03f, 1f),
    floatArrayOf(53.08f, 19.2f, 2.74f, .75f), floatArrayOf(60.9f, 26.68f, 2.74f, .75f), floatArrayOf(64.37f, 36.92f, 2.74f, .75f),
    floatArrayOf(62.73f, 47.62f, 2.74f, .75f), floatArrayOf(56.33f, 56.34f, 2.74f, .75f), floatArrayOf(58.14f, 10.44f, 2.44f, .5f),
    floatArrayOf(67.6f, 18.67f, 2.44f, .5f), floatArrayOf(73.3f, 29.85f, 2.44f, .5f), floatArrayOf(74.39f, 42.34f, 2.44f, .5f),
    floatArrayOf(70.72f, 54.34f, 2.44f, .5f), floatArrayOf(62.83f, 64.08f, 2.44f, .5f),
)

/** The Dotwave "Sound Note" mark. */
@Composable
fun DotMark(size: Dp, fg: Color = LocalDw.current.fg, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 100f
        MARK.forEach { (x, y, r, o) ->
            drawCircle(if (o < 0) DwRed else fg.copy(alpha = o), r * s, Offset(x * s, y * s))
        }
    }
}

/** Round dot-matrix cover generated from a seed (used when a song has no artwork). */
@Composable
fun DotArt(seed: String, modifier: Modifier = Modifier, cells: Int = 13, accent: Color = DwRed) {
    val c = LocalDw.current
    val h = remember(seed) { seed.hashCode() }
    Canvas(modifier) {
        val n = cells
        val gap = size.minDimension / n
        val r = gap * .36f
        val mid = (n - 1) / 2f
        val f1 = .5f + (abs(h) % 7) / 10f
        val f2 = .2f + (abs(h / 7) % 5) / 10f
        for (y in 0 until n) for (x in 0 until n) {
            val d = hypot(x - mid, y - mid)
            if (d > mid + .3f) continue
            val w = sin(x * f1 + y * f2) + cos(y * (f1 + .15f) + h % 3)
            val col = when {
                d < mid * .35f -> accent
                w > .7f -> c.fg
                else -> c.fg.copy(alpha = .16f)
            }
            drawCircle(col, r, Offset(gap * x + gap / 2, gap * y + gap / 2))
        }
    }
}

@Composable
fun Artwork(track: Track?, size: Dp, radius: Dp = 14.dp, modifier: Modifier = Modifier) {
    val c = LocalDw.current
    val shape = RoundedCornerShape(radius)
    Box(modifier.size(size).clip(shape).background(if (c.dark) Color(0xFF111111) else Color.White).border(1.dp, c.line, shape), contentAlignment = Alignment.Center) {
        val fallback: @Composable () -> Unit = { DotArt(track?.id ?: "dotwave", Modifier.size(size * .78f), cells = if (size < 60.dp) 9 else 13) }
        if (track?.artworkUrl != null) {
            SubcomposeAsyncImage(
                model = track.artworkUrl, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(), loading = { fallback() }, error = { fallback() },
            )
        } else fallback()
    }
}

@Composable
fun DwIcon(@DrawableRes id: Int, tint: Color = LocalDw.current.fg, size: Dp = 20.dp, description: String? = null) {
    Icon(painterResource(id), description, tint = tint, modifier = Modifier.size(size))
}

@Composable
fun RoundButton(
    @DrawableRes icon: Int, description: String, onClick: () -> Unit, size: Dp = 44.dp,
    bg: Color? = null, tint: Color = LocalDw.current.fg, iconSize: Dp = 19.dp, glass: Boolean = bg == null,
) {
    val shape = CircleShape
    var m = Modifier.size(size)
    m = if (glass) m.glass(shape) else m.clip(shape).background(bg ?: Color.Transparent)
    Box(m.clickable(role = Role.Button, onClickLabel = description, onClick = onClick), contentAlignment = Alignment.Center) {
        DwIcon(icon, tint, iconSize, description)
    }
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = LocalDw.current.sub, size: Int = 9) =
    Text(text.uppercase(), style = DwType.label(size), color = color, modifier = modifier, maxLines = 1, overflow = TextOverflow.Ellipsis)

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val c = LocalDw.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = DwType.body(17, FontWeight.Medium), color = c.fg)
        if (action != null && onAction != null) {
            Row(
                Modifier.height(30.dp).glass(RoundedCornerShape(15.dp)).clickable(onClick = onAction).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(action, style = DwType.body(12, FontWeight.SemiBold), color = c.fg)
                Spacer(Modifier.width(2.dp))
                DwIcon(R.drawable.ic_chevron_right, size = 14.dp)
            }
        } else if (action != null) Label(action)
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, dot: Color? = null) {
    val c = LocalDw.current
    val shape = RoundedCornerShape(18.dp)
    val m = if (selected) Modifier.clip(shape).background(c.activeBg) else Modifier.glass(shape)
    Row(m.height(36.dp).clickable(onClick = onClick).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (dot != null) { Box(Modifier.size(7.dp).clip(CircleShape).background(dot)); Spacer(Modifier.width(7.dp)) }
        Text(text, style = DwType.body(13, FontWeight.SemiBold), color = if (selected) c.activeFg else c.fg)
    }
}

@Composable
fun Toggle(checked: Boolean, onChange: (Boolean) -> Unit, description: String) {
    val c = LocalDw.current
    Box(
        Modifier.size(width = 46.dp, height = 28.dp).clip(RoundedCornerShape(14.dp))
            .background(if (checked) DwRed else c.dim)
            .clickable(role = Role.Switch, onClickLabel = description) { onChange(!checked) }
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) { Box(Modifier.size(22.dp).clip(CircleShape).background(Color.White)) }
}

/** An extra item for a song's menu (for example "Remove from this playlist"). */
data class MenuAction(@DrawableRes val icon: Int, val label: String, val run: () -> Unit)

/** Opens the song menu (play next, add to queue, add to playlist). Provided by the app root. */
class TrackMenuState {
    var track by mutableStateOf<Track?>(null); private set
    var extras by mutableStateOf<List<MenuAction>>(emptyList()); private set
    fun open(t: Track, more: List<MenuAction> = emptyList()) { extras = more; track = t }
    fun close() { track = null }
}
val LocalTrackMenu = staticCompositionLocalOf<TrackMenuState?> { null }

/**
 * A song in a list. Long-press, or the ⋮ button when [menu] is on, opens the song menu
 * with [menuExtras] added to it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track, onClick: () -> Unit, modifier: Modifier = Modifier, subtitle: String? = null,
    playing: Boolean = false, menu: Boolean = true, menuExtras: List<MenuAction> = emptyList(),
    trailing: @Composable (() -> Unit)? = null,
) {
    val c = LocalDw.current
    val sheet = LocalTrackMenu.current
    val openMenu = { sheet?.open(track, menuExtras); Unit }
    Row(
        modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = if (sheet != null) openMenu else null, onLongClickLabel = "Song options")
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(track, 50.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, style = DwType.body(15, FontWeight.Medium), color = if (playing) c.redText else c.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle ?: track.artist, style = DwType.body(12), color = c.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
        if (menu && sheet != null) Box(
            Modifier.size(width = 32.dp, height = 40.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Song options", onClick = openMenu),
            contentAlignment = Alignment.Center,
        ) { DwIcon(R.drawable.ic_more, c.sub, 18.dp) }
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    val c = LocalDw.current
    Column(modifier.fillMaxWidth().glass().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        DotArt(title, Modifier.size(56.dp), cells = 9)
        Spacer(Modifier.height(10.dp))
        Text(title, style = DwType.body(15, FontWeight.SemiBold), color = c.fg)
        Spacer(Modifier.height(4.dp))
        Text(body, style = DwType.body(12), color = c.sub)
    }
}

/** Loading indicator in the app's style: a row of dots lighting up one after another. */
@Composable
fun DotLoader(modifier: Modifier = Modifier, dots: Int = 5, dot: Dp = 7.dp) {
    val c = LocalDw.current
    val t = rememberInfiniteTransition(label = "loader")
    val phase by t.animateFloat(0f, dots.toFloat(), infiniteRepeatable(tween(dots * 160, easing = LinearEasing)), label = "phase")
    Canvas(modifier.size(width = dot * (dots * 2 - 1), height = dot)) {
        val r = size.height / 2
        for (i in 0 until dots) {
            // Distance behind the moving light, wrapping around: 0 = lit now.
            val d = ((phase - i) % dots + dots) % dots
            val on = (1f - d / 2.2f).coerceIn(0f, 1f)
            val col = if (on > .5f) DwRed.copy(alpha = on) else c.fg.copy(alpha = .18f + .5f * on)
            drawCircle(col, r * (.75f + .25f * on), Offset(r + i * 2 * size.height, r))
        }
    }
}

/** Determinate progress as a ring of dots (downloads). */
@Composable
fun DotRing(progress: Float, modifier: Modifier = Modifier, dots: Int = 12) {
    val c = LocalDw.current
    Canvas(modifier) {
        val r = size.minDimension / 2
        val dr = r * .16f
        val lit = (progress.coerceIn(0f, 1f) * dots).toInt()
        for (i in 0 until dots) {
            val a = Math.toRadians(-90.0 + i * 360.0 / dots)
            val o = Offset(center.x + (r - dr) * kotlin.math.cos(a).toFloat(), center.y + (r - dr) * sin(a).toFloat())
            drawCircle(if (i < lit) DwRed else c.fg.copy(alpha = .2f), dr, o)
        }
    }
}
