package app.dotwave.music.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import app.dotwave.music.R
import app.dotwave.music.model.formatDuration
import app.dotwave.music.ui.BottomChromePadding
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.components.Artwork
import app.dotwave.music.ui.components.Chip
import app.dotwave.music.ui.components.DwIcon
import app.dotwave.music.ui.components.EmptyState
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.Toggle
import app.dotwave.music.ui.components.TrackRow
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwRedSoft
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

private enum class Sort(val label: String) { NEWEST("Newest"), AZ("A–Z"), ARTIST("Artist") }

@Composable
fun DownloadsScreen(vm: MainViewModel, nav: NavHostController) {
    val c = LocalDw.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val active by vm.activeDownloads.collectAsStateWithLifecycle()
    val player by vm.playerUi.collectAsStateWithLifecycle()
    var sort by rememberSaveable { mutableStateOf(Sort.NEWEST) }
    val bytes = remember(downloads) { vm.storageBytes() }
    val list = remember(downloads, sort) {
        when (sort) {
            Sort.NEWEST -> downloads
            Sort.AZ -> downloads.sortedBy { it.title.lowercase() }
            Sort.ARTIST -> downloads.sortedBy { it.artist.lowercase() }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = BottomChromePadding)) {
        item {
            ScreenTitle("offline", nav)
            Spacer(Modifier.height(16.dp))
            Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(26.dp)).padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Offline mode", style = DwType.body(17, FontWeight.SemiBold), color = c.fg)
                        Text("Play only saved and on-phone music. No data used.", style = DwType.body(12), color = c.sub)
                    }
                    Toggle(s.offlineMode, vm::setOffline, "Offline mode")
                }
                Spacer(Modifier.height(14.dp))
                Canvas(Modifier.fillMaxWidth().height(14.dp)) {
                    val n = 40
                    val w = size.width / n
                    val filled = (bytes / (64.0 * 1024 * 1024)).toInt().coerceIn(if (bytes > 0) 1 else 0, n)
                    for (i in 0 until n) drawRoundRect(
                        if (i < filled) DwRed else c.dim, Offset(i * w + 1, 0f), Size(w - 3, size.height), CornerRadius(3f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Label("● Dotwave ${bytes.formatBytes()} · ${downloads.size} songs")
            }
            Spacer(Modifier.height(12.dp))
            LinkCard(vm)
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Saved for offline", style = DwType.body(17, FontWeight.Medium), color = c.fg, modifier = Modifier.weight(1f))
                Label("${downloads.size} songs")
            }
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(Sort.entries.toList()) { o -> Chip(o.label, sort == o, { sort = o }) }
            }
            Spacer(Modifier.height(8.dp))
        }
        items(active.values.toList(), key = { "a" + it.track.id }) { p ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(50.dp).clip(RoundedCornerShape(14.dp)).background(Color2A), contentAlignment = Alignment.Center) {
                    Text("${(p.progress * 100).toInt()}%", style = DwType.dot(15), color = DwRedSoft)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.track.title, style = DwType.body(14, FontWeight.Medium), color = c.fg, maxLines = 1)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(c.dim)) {
                        Box(Modifier.fillMaxWidth(p.progress.coerceIn(0f, 1f)).height(4.dp).background(DwRedSoft))
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(40.dp).clip(CircleShape).clickable { vm.cancelDownload(p.track.id) }, contentAlignment = Alignment.Center) {
                    DwIcon(R.drawable.ic_close, c.fg, 16.dp, "Cancel download")
                }
            }
        }
        if (list.isEmpty() && active.isEmpty()) item {
            EmptyState("No downloads yet", "In Explore, tap the download icon on any free song the artist lets you save.")
        }
        itemsIndexed(list, key = { _, t -> t.id }) { i, t ->
            TrackRow(
                t, { vm.play(list, i) }, playing = player.track?.id == t.id,
                subtitle = "${t.artist} · ${t.durationMs.formatDuration()} · ${t.source.label}",
                trailing = {
                    Box(Modifier.size(40.dp).clip(CircleShape).clickable { vm.removeDownload(t) }, contentAlignment = Alignment.Center) {
                        DwIcon(R.drawable.ic_trash, c.sub, 17.dp, "Remove download")
                    }
                },
            )
        }
    }
}

private val Color2A = androidx.compose.ui.graphics.Color(0xFF2A0507)
