package app.dotwave.music.ui.screens

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import app.dotwave.music.R
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.components.Chip
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.RoundButton
import app.dotwave.music.ui.components.TrackRow
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

/** Synced lyrics (LRCLIB) and the play queue. */
@Composable
fun LyricsScreen(vm: MainViewModel, nav: NavHostController, queue: Boolean = false) {
    val c = LocalDw.current
    val p by vm.playerUi.collectAsStateWithLifecycle()
    val lyr by vm.lyrics.collectAsStateWithLifecycle()
    var showQueue by rememberSaveable { mutableStateOf(queue) }
    val t = p.track
    LaunchedEffect(t?.id) { t?.let(vm::loadLyrics) }
    val list = rememberLazyListState()

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundButton(R.drawable.ic_chevron_down, "Close", { nav.popBackStack() })
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(t?.title ?: "Nothing playing", style = DwType.body(16, FontWeight.SemiBold), color = c.fg, maxLines = 1)
                Text(t?.artist.orEmpty(), style = DwType.body(12), color = c.sub, maxLines = 1)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row {
            Chip("Lyrics", !showQueue, { showQueue = false }); Spacer(Modifier.padding(4.dp)); Chip("Queue · ${p.queue.size}", showQueue, { showQueue = true })
        }
        Spacer(Modifier.height(12.dp))
        if (showQueue) {
            app.dotwave.music.ui.components.ReorderList(
                p.queue, key = { i, q -> "$i-${q.id}" }, onMove = { f, to -> vm.player.moveInQueue(f, to) },
                modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp),
                header = { item { Label("Hold ⠿ and drag to reorder · ✕ removes", modifier = Modifier.padding(bottom = 6.dp)) } },
            ) { i, q, handle, _ ->
                val current = i == p.index
                TrackRow(q, { vm.player.skipTo(i) }, playing = current, subtitle = if (current) "Now playing" else q.artist, trailing = {
                    if (!current) androidx.compose.foundation.layout.Box(
                        Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape).clickable(onClickLabel = "Remove from queue") { vm.player.removeFromQueue(i) },
                        contentAlignment = Alignment.Center,
                    ) { app.dotwave.music.ui.components.DwIcon(R.drawable.ic_close, c.sub, 14.dp) }
                    androidx.compose.foundation.layout.Box(handle.size(40.dp), contentAlignment = Alignment.Center) {
                        app.dotwave.music.ui.components.DwIcon(R.drawable.ic_drag, c.sub, 18.dp, "Drag to reorder")
                    }
                })
            }
            return@Column
        }
        val l = lyr?.takeIf { it.first == t?.id }?.second
        when {
            t == null -> {}
            lyr?.first == t.id && l == null -> Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { app.dotwave.music.ui.components.DotLoader() }
            l != null && l.synced.isNotEmpty() -> {
                val idx = l.synced.indexOfLast { it.timeMs <= p.positionMs + 300 }.coerceAtLeast(0)
                LaunchedEffect(idx) { list.animateScrollToItem((idx - 2).coerceAtLeast(0)) }
                LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 200.dp)) {
                    itemsIndexed(l.synced) { i, line ->
                        Text(
                            line.text.ifBlank { "· · ·" },
                            style = DwType.body(if (i == idx) 30 else 24, if (i == idx) FontWeight.Medium else FontWeight.Light),
                            color = when { i == idx -> c.fg; i < idx -> c.fg.copy(alpha = .35f); else -> c.fg.copy(alpha = .55f) },
                            modifier = Modifier.fillMaxWidth().clickable { vm.player.seekTo(line.timeMs) }.padding(vertical = 8.dp),
                        )
                    }
                }
            }
            l?.plain != null -> LazyColumn { item { Text(l.plain, style = DwType.body(20, FontWeight.Light), color = c.fg) } }
            else -> Column {
                Text("No lyrics found for this song.", style = DwType.body(16), color = c.sub)
                Spacer(Modifier.height(6.dp))
                Label("Lyrics come from LRCLIB, an open lyrics database")
            }
        }
    }
}
