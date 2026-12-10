package app.dotwave.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dotwave.music.R
import app.dotwave.music.data.online.Http
import app.dotwave.music.model.Track
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.components.Artwork
import app.dotwave.music.ui.components.DotArt
import app.dotwave.music.ui.components.DwIcon
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.TrackMenuState
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

/** The song menu: play next, add to queue, add to a playlist, plus any extras from the list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackMenuHost(vm: MainViewModel, menu: TrackMenuState) {
    val t = menu.track ?: return
    val c = LocalDw.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var picking by remember(t) { mutableStateOf(false) }
    var naming by remember(t) { mutableStateOf(false) }
    val playlists by vm.playlists.collectAsStateWithLifecycle()

    ModalBottomSheet(
        onDismissRequest = { menu.close() }, sheetState = sheet,
        containerColor = c.tile, contentColor = c.fg,
        dragHandle = { Box(Modifier.padding(top = 10.dp).size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(c.fg.copy(alpha = .2f))) },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
            Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Artwork(t, 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.title, style = DwType.body(15, FontWeight.SemiBold), color = c.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(t.artist, style = DwType.body(12), color = c.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
            if (!picking) {
                MenuRow(R.drawable.ic_play_next, "Play next") { vm.playNext(t); menu.close() }
                MenuRow(R.drawable.ic_queue, "Add to queue") { vm.addToQueue(t); menu.close() }
                MenuRow(R.drawable.ic_playlist_add, "Add to playlist") { picking = true }
                menu.extras.forEach { a -> MenuRow(a.icon, a.label) { a.run(); menu.close() } }
            } else {
                Label("Add to playlist", modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                MenuRow(R.drawable.ic_plus, "New playlist", accent = true) { naming = true }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(playlists, key = { it.playlist.id }) { p ->
                        PlaylistRow(p.playlist.name, p.count, p.firstJson) {
                            vm.addToPlaylist(p.playlist.id, p.playlist.name, listOf(t)); menu.close()
                        }
                    }
                }
            }
        }
    }
    if (naming) NameDialog("New playlist", "", "Create", onDismiss = { naming = false }) { name ->
        naming = false; vm.createPlaylist(name, listOf(t)); menu.close()
    }
}

@Composable
private fun MenuRow(icon: Int, label: String, accent: Boolean = false, onClick: () -> Unit) {
    val c = LocalDw.current
    Row(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(18.dp)).background(if (accent) DwRed else c.fg.copy(alpha = .06f)), contentAlignment = Alignment.Center) {
            DwIcon(icon, if (accent) androidx.compose.ui.graphics.Color.White else c.fg, 18.dp)
        }
        Spacer(Modifier.width(14.dp))
        Text(label, style = DwType.body(15, FontWeight.Medium), color = c.fg)
    }
}

/** A playlist in a list: dot cover (or the first song's art), name and count. */
@Composable
fun PlaylistRow(name: String, count: Int, firstJson: String?, trailing: @Composable (() -> Unit)? = null, onClick: () -> Unit) {
    val c = LocalDw.current
    val first = remember(firstJson) { firstJson?.let { runCatching { Http.json.decodeFromString<Track>(it) }.getOrNull() } }
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (first?.artworkUrl != null) Artwork(first, 52.dp, 16.dp)
        else Box(Modifier.size(52.dp).glass(RoundedCornerShape(16.dp)).padding(8.dp)) { DotArt("pl-$name", Modifier.size(36.dp), cells = 7) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = DwType.body(15, FontWeight.Medium), color = c.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (count == 1) "1 song" else "$count songs", style = DwType.body(12), color = c.sub)
        }
        trailing?.invoke()
    }
}

/** Asks for a name (new playlist, rename). */
@Composable
fun NameDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val c = LocalDw.current
    var text by rememberSaveable { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val ok = text.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.tile,
        title = { Text(title, style = DwType.body(18, FontWeight.SemiBold), color = c.fg) },
        text = {
            Box(Modifier.fillMaxWidth().height(50.dp).glass(RoundedCornerShape(16.dp)).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) Text("Playlist name", style = DwType.body(15), color = c.sub)
                BasicTextField(
                    text, { if (it.length <= 60) text = it }, singleLine = true,
                    textStyle = DwType.body(15).copy(color = c.fg), cursorBrush = SolidColor(DwRed),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (ok) onConfirm(text.trim()) }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
        },
        confirmButton = { TextButton({ onConfirm(text.trim()) }, enabled = ok) { Text(confirm, color = if (ok) c.redText else c.sub) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = c.sub) } },
    )
}
