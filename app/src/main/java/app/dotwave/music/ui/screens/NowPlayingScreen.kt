package app.dotwave.music.ui.screens

import androidx.compose.animation.core.animateDpAsState
import app.dotwave.music.ui.components.rememberHaptics
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.navigation.NavHostController
import app.dotwave.music.R
import app.dotwave.music.model.formatDuration
import app.dotwave.music.playback.SleepTimer
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.Routes
import app.dotwave.music.ui.components.Artwork
import app.dotwave.music.ui.components.LiveDotArt
import app.dotwave.music.ui.components.loadDotPixels
import androidx.compose.runtime.produceState
import app.dotwave.music.ui.components.DwIcon
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.RoundButton
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun NowPlayingScreen(vm: MainViewModel, nav: NavHostController) {
    val c = LocalDw.current
    val p by vm.playerUi.collectAsStateWithLifecycle()
    val sleepEnd by SleepTimer.endsAt.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val t = p.track
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val hx = rememberHaptics()
    val scope = rememberCoroutineScope()
    // Swipe on the artwork: left/right changes the song, down closes the player.
    val swipeX = remember { Animatable(0f) }
    val swipeY = remember { Animatable(0f) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(R.drawable.ic_chevron_down, "Close player", { nav.popBackStack() })
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Label(if (t?.isOffline == true) "Playing offline" else "Playing from ${t?.source?.label ?: "Dotwave"}")
                Text(t?.album?.ifBlank { null } ?: "Queue · ${p.queue.size} songs", style = DwType.body(13, FontWeight.Medium), color = c.fg, maxLines = 1)
            }
            RoundButton(R.drawable.ic_eq, "Equalizer", { nav.navigate(Routes.EQ) })
        }
        Spacer(Modifier.height(18.dp))

        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .graphicsLayer {
                    translationX = swipeX.value; translationY = swipeY.value.coerceAtLeast(0f)
                    alpha = 1f - (abs(swipeX.value) / size.width).coerceIn(0f, .6f)
                }
                .pointerInput(t?.id) {
                    val far = 90.dp.toPx()
                    detectDragGestures(
                        onDragEnd = {
                            val dx = swipeX.value; val dy = swipeY.value
                            scope.launch {
                                when {
                                    abs(dx) > far && abs(dx) > abs(dy) -> {
                                        hx.bump()
                                        if (dx < 0) vm.player.next() else vm.player.previous()
                                        swipeX.animateTo(if (dx < 0) -size.width.toFloat() else size.width.toFloat(), tween(120))
                                        swipeX.snapTo(if (dx < 0) size.width * .4f else -size.width * .4f)
                                        launch { swipeY.animateTo(0f) }
                                        swipeX.animateTo(0f, spring(dampingRatio = .8f))
                                    }
                                    dy > far * 1.3f && dy > abs(dx) -> { hx.tap(); nav.popBackStack() }
                                    else -> { launch { swipeX.animateTo(0f, spring()) }; swipeY.animateTo(0f, spring()) }
                                }
                            }
                        },
                        onDragCancel = { scope.launch { swipeX.animateTo(0f); swipeY.animateTo(0f) } },
                    ) { change, drag ->
                        change.consume()
                        scope.launch { swipeX.snapTo(swipeX.value + drag.x); swipeY.snapTo(swipeY.value + drag.y) }
                    }
                }
                .glass(RoundedCornerShape(36.dp)).padding(26.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Artwork (online or the phone's album art) drawn as dots; a generated pattern otherwise.
            val pixels by produceState<IntArray?>(null, t?.artworkUrl) { value = loadDotPixels(ctx, t?.artworkUrl, 25) }
            if (pixels != null) LiveDotArt(t?.id ?: "dotwave", p.isPlaying, Modifier.fillMaxSize(), cells = 25, pixels = pixels)
            else LiveDotArt(t?.id ?: "dotwave", p.isPlaying, Modifier.fillMaxSize(), cells = 21)
        }

        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t?.title ?: "Nothing playing", style = DwType.body(28), color = c.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t?.artist ?: "Pick a song to start", style = DwType.body(14), color = c.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (t != null) { DownloadButton(t, vm); LikeButton(t, vm, 22) }
        }

        Spacer(Modifier.height(18.dp))
        DotSeekBar(p.positionMs, p.durationMs, onTick = hx::tick) { vm.player.seekTo(it) }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Label(p.positionMs.formatDuration(), modifier = Modifier.weight(1f))
            // Shown only when speed or pitch is changed; tap to adjust.
            if (abs(s.speed - 1f) > .01f || s.pitchSemitones != 0) {
                val tag = listOfNotNull(
                    "%.2f×".format(s.speed).takeIf { abs(s.speed - 1f) > .01f },
                    ("%+d".format(s.pitchSemitones) + " pitch").takeIf { s.pitchSemitones != 0 },
                ).joinToString(" · ")
                Label(tag, color = c.redText, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { nav.navigate(Routes.EQ) }.padding(horizontal = 8.dp, vertical = 2.dp))
                Spacer(Modifier.weight(1f))
            }
            Label("-" + (p.durationMs - p.positionMs).coerceAtLeast(0).formatDuration())
        }

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconTap(R.drawable.ic_shuffle, "Shuffle", if (p.shuffle) c.redText else c.sub) { hx.tap(); vm.player.toggleShuffle() }
            RoundButton(R.drawable.ic_prev, "Previous", { hx.tap(); vm.player.previous() }, size = 56.dp)
            Box(
                Modifier.size(78.dp).clip(CircleShape).background(DwRed).clickable { hx.tap(); vm.player.toggle() },
                contentAlignment = Alignment.Center,
            ) { DwIcon(if (p.isPlaying) R.drawable.ic_pause else R.drawable.ic_play, Color.White, 28.dp, if (p.isPlaying) "Pause" else "Play") }
            RoundButton(R.drawable.ic_next, "Next", { hx.tap(); vm.player.next() }, size = 56.dp)
            Box {
                IconTap(R.drawable.ic_repeat, "Repeat", if (p.repeat != Player.REPEAT_MODE_OFF) c.redText else c.sub) { hx.tap(); vm.player.cycleRepeat() }
                if (p.repeat == Player.REPEAT_MODE_ONE) Text("1", style = DwType.label(8), color = c.redText, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
            }
        }

        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            BottomPill(R.drawable.ic_lyrics, "Lyrics") { nav.navigate(Routes.LYRICS) }
            BottomPill(R.drawable.ic_moon, if (sleepEnd != null) "Sleep on" else "Sleep ${s.sleepMinutes}m", active = sleepEnd != null) { vm.player.toggleSleep() }
            BottomPill(R.drawable.ic_queue, "Queue") { nav.navigate(Routes.QUEUE) }
        }
    }
}

@Composable
private fun IconTap(icon: Int, label: String, tint: Color, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) { DwIcon(icon, tint, 20.dp, label) }
}

@Composable
private fun BottomPill(icon: Int, label: String, active: Boolean = false, onClick: () -> Unit) {
    val c = LocalDw.current
    val shape = RoundedCornerShape(20.dp)
    val m = if (active) Modifier.clip(shape).background(c.activeBg) else Modifier.glass(shape)
    Row(m.height(40.dp).clickable(onClick = onClick).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        DwIcon(icon, if (active) c.activeFg else c.fg, 16.dp); Spacer(Modifier.width(8.dp))
        Label(label, color = if (active) c.activeFg else c.fg)
    }
}

/**
 * Seek bar as a row of dots, like Glyph lights: played dots full, the rest faint, the
 * playhead a bigger red dot that grows while you drag. Tap or drag anywhere to seek.
 */
@Composable
fun DotSeekBar(pos: Long, dur: Long, onTick: () -> Unit = {}, onSeek: (Long) -> Unit) {
    val c = LocalDw.current
    var dragFrac by remember { mutableStateOf<Float?>(null) }
    val frac = dragFrac ?: if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
    val head by animateDpAsState(if (dragFrac != null) 7.dp else 5.dp, label = "head")
    var lastDot by remember { mutableStateOf(-1) }
    val dots = remember { mutableStateOf(30) }
    // A faint tick each time the playhead passes a dot while dragging.
    fun drag(f: Float) {
        dragFrac = f
        val i = (f * (dots.value - 1)).toInt()
        if (i != lastDot) { if (lastDot >= 0) onTick(); lastDot = i }
    }
    Canvas(
        Modifier.fillMaxWidth().height(32.dp)
            .pointerInput(dur) { detectTapGestures { o -> if (dur > 0) onSeek((o.x / size.width * dur).toLong()) } }
            .pointerInput(dur) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> lastDot = -1; if (dur > 0) drag((o.x / size.width).coerceIn(0f, 1f)) },
                    onDragEnd = { dragFrac?.let { if (dur > 0) onSeek((it * dur).toLong()) }; dragFrac = null },
                    onDragCancel = { dragFrac = null },
                ) { change, _ -> if (dur > 0) drag((change.position.x / size.width).coerceIn(0f, 1f)) }
            },
    ) {
        val hr = head.toPx()
        val r = 2.dp.toPx()
        val cy = size.height / 2
        // The row runs edge to edge inside the playhead's radius so it never gets clipped.
        val left = 7.dp.toPx()
        val width = size.width - 2 * left
        val n = (width / 10.dp.toPx()).toInt().coerceAtLeast(2) + 1
        dots.value = n
        val step = width / (n - 1)
        val hx = left + width * frac
        for (i in 0 until n) {
            val x = left + i * step
            if (abs(x - hx) < hr + r) continue // leave room around the playhead
            drawCircle(if (x < hx) c.fg else c.fg.copy(alpha = .22f), r, Offset(x, cy))
        }
        drawCircle(DwRed, hr, Offset(hx, cy))
    }
}
