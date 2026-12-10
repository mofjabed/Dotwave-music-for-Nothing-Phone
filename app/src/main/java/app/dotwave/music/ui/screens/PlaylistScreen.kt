package app.dotwave.music.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import app.dotwave.music.R
import app.dotwave.music.model.Track
import app.dotwave.music.model.formatDuration
import app.dotwave.music.ui.BottomChromePadding
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.components.DotArt
import app.dotwave.music.ui.components.DwIcon
import app.dotwave.music.ui.components.EmptyState
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.MenuAction
import app.dotwave.music.ui.components.ReorderList
import app.dotwave.music.ui.components.RoundButton
import app.dotwave.music.ui.components.TrackRow
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

/** One playlist: play, shuffle, rename, delete, and drag songs into order. */
@Composable
fun PlaylistScreen(vm: MainViewModel, nav: NavHostController, id: Long) {
    val c = LocalDw.current
    val pl by remember(id) { vm.playlist(id) }.collectAsStateWithLifecycle(null)
    val tracks by remember(id) { vm.playlistTracks(id) }.collectAsStateWithLifecycle(emptyList<Track>())
    val player by vm.playerUi.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val name = pl?.name ?: ""

    ReorderList(
        tracks, key = { i, t -> "$i-${t.id}" }, onMove = { f, t -> vm.movePlaylistTrack(id, f, t) },
        modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = BottomChromePadding),
        header = {
            item {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoundButton(R.drawable.ic_back, "Back", { nav.popBackStack() })
                    Spacer(Modifier.weight(1f))
                    RoundButton(R.drawable.ic_edit, "Rename playlist", { renaming = true })
                    Spacer(Modifier.width(8.dp))
                    RoundButton(R.drawable.ic_trash, "Delete playlist", { deleting = true })
                }
                Spacer(Modifier.height(22.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(96.dp).glass(RoundedCornerShape(26.dp)).padding(14.dp)) { DotArt("pl-$name", Modifier.fillMaxSize(), cells = 9) }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Label("Playlist")
                        Text(name, style = DwType.body(26), color = c.fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val total = tracks.sumOf { it.durationMs }
                        Text(
                            (if (tracks.size == 1) "1 song" else "${tracks.size} songs") + if (total > 0) " · ${total.formatDuration()}" else "",
                            style = DwType.body(13), color = c.sub,
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill(R.drawable.ic_play, "Play", filled = true, enabled = tracks.isNotEmpty(), modifier = Modifier.weight(1f)) { vm.play(tracks, 0) }
                    Pill(R.drawable.ic_shuffle, "Shuffle", enabled = tracks.isNotEmpty(), modifier = Modifier.weight(1f)) { vm.shuffle(tracks) }
                }
                Spacer(Modifier.height(14.dp))
                if (tracks.isEmpty()) EmptyState("No songs yet", "On any song, tap ⋮ and choose Add to playlist.")
                else Label("Hold ⠿ and drag to reorder", modifier = Modifier.padding(bottom = 4.dp))
            }
        },
    ) { i, t, handle, _ ->
        TrackRow(
            t, { vm.play(tracks, i) }, playing = player.track?.id == t.id,
            menuExtras = listOf(MenuAction(R.drawable.ic_close, "Remove from this playlist") { vm.removeFromPlaylist(id, i); vm.toast("Removed from $name") }),
            trailing = { Box(handle.size(40.dp), contentAlignment = Alignment.Center) { DwIcon(R.drawable.ic_drag, c.sub, 18.dp, "Drag to reorder") } },
        )
    }

    if (renaming) NameDialog("Rename playlist", name, "Save", onDismiss = { renaming = false }) { vm.renamePlaylist(id, it); renaming = false }
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false }, containerColor = c.tile,
        title = { Text("Delete “$name”?", style = DwType.body(18, FontWeight.SemiBold), color = c.fg) },
        text = { Text("The playlist goes away. The songs stay on your phone and in your library.", style = DwType.body(14), color = c.sub) },
        confirmButton = { TextButton({ deleting = false; vm.deletePlaylist(id); vm.toast("Playlist deleted"); nav.popBackStack() }) { Text("Delete", color = c.redText) } },
        dismissButton = { TextButton({ deleting = false }) { Text("Cancel", color = c.sub) } },
    )
}

@Composable
private fun Pill(icon: Int, label: String, filled: Boolean = false, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalDw.current
    val shape = RoundedCornerShape(24.dp)
    val base = if (filled) Modifier.clip(shape).background(if (enabled) DwRed else c.fg.copy(alpha = .1f)) else Modifier.glass(shape)
    Row(
        modifier.height(48.dp).then(base).clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = if (filled) Color.White else c.fg
        DwIcon(icon, tint, 16.dp); Spacer(Modifier.width(8.dp))
        Text(label, style = DwType.body(14, FontWeight.SemiBold), color = tint)
    }
}
