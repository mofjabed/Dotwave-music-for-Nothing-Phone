package app.dotwave.music.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import app.dotwave.music.R
import app.dotwave.music.ui.BottomChromePadding
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.components.DwIcon
import app.dotwave.music.ui.components.EmptyState
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.TrackRow
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

@Composable
fun SearchScreen(vm: MainViewModel, nav: NavHostController) {
    val c = LocalDw.current
    val st by vm.search.collectAsStateWithLifecycle()
    val player by vm.playerUi.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val undo by vm.recentUndo.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = BottomChromePadding)) {
        item {
            ScreenTitle("search")
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().height(52.dp).glass(RoundedCornerShape(26.dp)).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                DwIcon(R.drawable.ic_search, c.sub, 19.dp)
                Spacer(Modifier.width(12.dp))
                BasicTextField(
                    value = st.query, onValueChange = vm::search, singleLine = true,
                    textStyle = DwType.body(15).copy(color = c.fg), cursorBrush = SolidColor(DwRed),
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    decorationBox = { inner -> Box { if (st.query.isEmpty()) Text("Songs, artists, albums", style = DwType.body(15), color = c.sub); inner() } },
                )
            }
            Spacer(Modifier.height(18.dp))
        }
        if (st.query.isBlank()) {
            undo?.let { msg -> item(key = "undo") { UndoBar(msg, vm::undoRecent); Spacer(Modifier.height(12.dp)) } }
            if (recent.isNotEmpty()) {
                item(key = "recentHeader") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Label("Recently played", Modifier.weight(1f))
                        Text(
                            "CLEAR ALL", style = DwType.label(10), color = c.redText,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { vm.clearRecent() }.padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                }
                itemsIndexed(recent.take(12), key = { _, t -> "r" + t.id }) { i, t ->
                    TrackRow(t, { vm.play(recent, i) }, Modifier.animateItem(), playing = player.track?.id == t.id, trailing = {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).clickable(onClickLabel = "Remove from recently played") { vm.removeRecent(t) },
                            contentAlignment = Alignment.Center,
                        ) { DwIcon(R.drawable.ic_close, c.sub, 16.dp) }
                    })
                }
            } else if (undo == null) item { EmptyState("Find any song", "Search your phone, your downloads and free online music at once.") }
            return@LazyColumn
        }
        if (app.dotwave.music.data.online.LinkResolver.looksLikeLink(st.query)) {
            item(key = "link") {
                LinkSearchCard(vm, st.query)
                Spacer(Modifier.height(10.dp))
                Text("Songs from $LINK_SITES can be saved when the artist allows it.", style = DwType.body(12), color = c.sub)
            }
            return@LazyColumn
        }
        if (st.offline.isNotEmpty()) {
            item { Label("On this phone · ${st.offline.size}"); Spacer(Modifier.height(6.dp)) }
            itemsIndexed(st.offline, key = { _, t -> "o" + t.id }) { i, t ->
                TrackRow(t, { vm.play(st.offline, i) }, playing = player.track?.id == t.id, subtitle = "${t.artist} · ${t.source.label}")
            }
            item { Spacer(Modifier.height(14.dp)) }
        }
        item { Label("Free online" + if (st.online.isNotEmpty()) " · ${st.online.size}" else ""); Spacer(Modifier.height(6.dp)) }
        if (st.loading) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { app.dotwave.music.ui.components.DotLoader() } }
        else if (st.online.isEmpty()) item {
            val s by vm.settings.collectAsStateWithLifecycle()
            Text(
                when { s.offlineMode -> "Offline mode is on. Switch to Online on Home to search free music."; !s.freeMusic -> "Free music is off in Settings → Sources."; else -> "No online results." },
                style = DwType.body(13), color = c.sub,
            )
        }
        itemsIndexed(st.online, key = { _, t -> "n" + t.id }) { i, t ->
            TrackRow(t, { vm.play(st.online, i) }, playing = player.track?.id == t.id, subtitle = "${t.artist} · ${t.source.label}", trailing = { DownloadButton(t, vm) })
        }
    }
}

/** "Removed …  UNDO" bar shown for a few seconds after removing from Recently played. */
@Composable
private fun UndoBar(message: String, onUndo: () -> Unit) {
    val c = LocalDw.current
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp)).padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, style = DwType.body(13), color = c.fg, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(
            "UNDO", style = DwType.label(10), color = c.redText,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onUndo).padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}
