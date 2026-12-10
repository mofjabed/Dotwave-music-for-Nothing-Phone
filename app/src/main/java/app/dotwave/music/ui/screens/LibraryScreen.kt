package app.dotwave.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import app.dotwave.music.R
import app.dotwave.music.model.Track
import app.dotwave.music.ui.BottomChromePadding
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.Routes
import app.dotwave.music.ui.components.Artwork
import app.dotwave.music.ui.components.DotArt
import app.dotwave.music.ui.components.DwIcon
import app.dotwave.music.ui.components.EmptyState
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.Toggle
import app.dotwave.music.ui.components.TrackRow
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

private enum class LibTab { Songs, Playlists, Albums, Artists, Liked }

@Composable
fun LibraryScreen(vm: MainViewModel, nav: NavHostController) {
    val c = LocalDw.current
    val phone by vm.phone.collectAsStateWithLifecycle()
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val liked by vm.liked.collectAsStateWithLifecycle()
    val player by vm.playerUi.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(LibTab.Songs) }
    var onlyDownloaded by rememberSaveable { mutableStateOf(false) }
    var openGroup by rememberSaveable { mutableStateOf<String?>(null) }
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    var creating by rememberSaveable { mutableStateOf(false) }

    val songs = remember(phone, downloads, onlyDownloaded) {
        (if (onlyDownloaded) downloads else downloads + phone).distinctBy { it.id }
    }
    val likedShown = remember(liked, onlyDownloaded) { if (onlyDownloaded) liked.filter { it.isOffline } else liked }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = BottomChromePadding)) {
        item {
            ScreenTitle("library")
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    Modifier.weight(1f).height(200.dp).clip(RoundedCornerShape(26.dp)).background(Color(0xFFF2F2F2))
                        .clickable { tab = LibTab.Liked; openGroup = null }.padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    DotArt("heart-liked", Modifier.size(64.dp), cells = 9)
                    Column {
                        Text("${liked.size}", style = DwType.dot(42), color = Color.Black)
                        Text("Liked songs", style = DwType.body(16, FontWeight.SemiBold), color = Color.Black)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmallCard(R.drawable.ic_download, "Downloads", "${downloads.size} saved") { nav.navigate(Routes.DOWNLOADS) }
                    SmallCard(R.drawable.ic_phone, "On this phone", "${phone.size} files") { tab = LibTab.Songs; onlyDownloaded = false; openGroup = null }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().height(44.dp).glass(RoundedCornerShape(22.dp)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                LibTab.entries.forEach { t ->
                    val sel = t == tab
                    Box(
                        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(if (sel) c.activeBg else Color.Transparent)
                            .clickable(role = Role.Tab) { tab = t; openGroup = null },
                        contentAlignment = Alignment.Center,
                    ) { Text(t.name, style = DwType.body(12, FontWeight.SemiBold), color = if (sel) c.activeFg else c.sub, maxLines = 1) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
                DwIcon(R.drawable.ic_download, c.fg, 16.dp); Spacer(Modifier.width(8.dp))
                Text("Downloaded only", style = DwType.body(13, FontWeight.Medium), color = c.fg); Spacer(Modifier.width(8.dp))
                Label("${downloads.size} saved", modifier = Modifier.weight(1f))
                Toggle(onlyDownloaded, { onlyDownloaded = it }, "Show downloaded only")
            }
            Spacer(Modifier.height(6.dp))
        }

        when (tab) {
            LibTab.Playlists -> {
                item {
                    Row(Modifier.fillMaxWidth().clickable { creating = true }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(DwRed), contentAlignment = Alignment.Center) { DwIcon(R.drawable.ic_plus, Color.White, 20.dp) }
                        Spacer(Modifier.width(14.dp))
                        Text("New playlist", style = DwType.body(15, FontWeight.SemiBold), color = c.fg)
                    }
                }
                if (playlists.isEmpty()) item {
                    Spacer(Modifier.height(8.dp))
                    EmptyState("No playlists yet", "Make one here, or tap ⋮ on any song and choose Add to playlist.")
                }
                items(playlists, key = { "pl" + it.playlist.id }) { p ->
                    PlaylistRow(p.playlist.name, p.count, p.firstJson, trailing = { DwIcon(R.drawable.ic_chevron_right, c.sub, 18.dp) }) {
                        nav.navigate(Routes.playlist(p.playlist.id))
                    }
                }
            }
            LibTab.Songs, LibTab.Liked -> {
                val list = if (tab == LibTab.Songs) songs else likedShown
                if (list.isEmpty()) item {
                    EmptyState(
                        if (tab == LibTab.Liked) "No liked songs yet" else "No songs found",
                        if (tab == LibTab.Liked) "Tap ♥ on the player to keep songs here." else "Allow music access, or save free songs from Explore.",
                    )
                } else {
                    item { ShuffleRow(list.size) { vm.shuffle(list) } }
                    itemsIndexed(list, key = { _, t -> t.id }) { i, t ->
                        TrackRow(t, { vm.play(list, i) }, playing = player.track?.id == t.id, subtitle = "${t.artist} · ${if (t.isOffline) "Saved" else "Streaming"}",
                            trailing = { LikeButton(t, vm) })
                    }
                }
            }
            LibTab.Albums, LibTab.Artists -> {
                val groups = songs.groupBy { if (tab == LibTab.Albums) it.album.ifBlank { "Unknown album" } else it.artist.ifBlank { "Unknown artist" } }
                    .toSortedMap(String.CASE_INSENSITIVE_ORDER)
                val open = openGroup
                if (open != null && groups[open] != null) {
                    val list = groups[open]!!
                    item {
                        Row(Modifier.fillMaxWidth().clickable { openGroup = null }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            DwIcon(R.drawable.ic_back, c.fg, 18.dp); Spacer(Modifier.width(8.dp))
                            Text(open, style = DwType.body(18, FontWeight.Medium), color = c.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        ShuffleRow(list.size) { vm.shuffle(list) }
                    }
                    itemsIndexed(list, key = { _, t -> "g" + t.id }) { i, t -> TrackRow(t, { vm.play(list, i) }, playing = player.track?.id == t.id) }
                } else if (groups.isEmpty()) item { EmptyState("Nothing here yet", "Your phone's music shows up here once Dotwave can read it.") }
                else items(groups.entries.toList(), key = { it.key }) { (name, list) ->
                    GroupRow(name, list) { openGroup = name }
                }
            }
        }
    }
    if (creating) NameDialog("New playlist", "", "Create", onDismiss = { creating = false }) { name ->
        creating = false
        vm.createPlaylist(name) { id -> nav.navigate(Routes.playlist(id)) }
    }
}

@Composable
private fun SmallCard(icon: Int, title: String, sub: String, onClick: () -> Unit) {
    val c = LocalDw.current
    Column(
        Modifier.fillMaxWidth().height(95.dp).glass(RoundedCornerShape(22.dp)).clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        DwIcon(icon, c.fg, 20.dp)
        Column { Text(title, style = DwType.body(14, FontWeight.SemiBold), color = c.fg); Label(sub) }
    }
}

@Composable
private fun ShuffleRow(count: Int, onClick: () -> Unit) {
    val c = LocalDw.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(18.dp)).background(DwRed), contentAlignment = Alignment.Center) { DwIcon(R.drawable.ic_shuffle, Color.White, 16.dp) }
        Spacer(Modifier.width(12.dp))
        Text("Shuffle all", style = DwType.body(14, FontWeight.SemiBold), color = c.fg, modifier = Modifier.weight(1f))
        Label("$count songs")
    }
}

@Composable
private fun GroupRow(name: String, list: List<Track>, onClick: () -> Unit) {
    val c = LocalDw.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Artwork(list.first(), 56.dp, 16.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = DwType.body(15, FontWeight.Medium), color = c.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${list.size} songs", style = DwType.body(12), color = c.sub)
        }
        DwIcon(R.drawable.ic_chevron_right, c.sub, 18.dp)
    }
}
