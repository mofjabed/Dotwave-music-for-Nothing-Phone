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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import app.dotwave.music.R
import app.dotwave.music.data.online.Audius
import app.dotwave.music.ui.BottomChromePadding
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.Routes
import app.dotwave.music.ui.components.Chip
import app.dotwave.music.ui.components.DwIcon
import app.dotwave.music.ui.components.EmptyState
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.TrackRow
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

@Composable
fun ExploreScreen(vm: MainViewModel, nav: NavHostController) {
    val c = LocalDw.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val player by vm.playerUi.collectAsStateWithLifecycle()
    LaunchedEffect(s.offlineMode, s.freeMusic, s.audius, s.jamendo, s.jamendoClientId) { vm.loadOnline() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, bottom = BottomChromePadding)) {
        item {
            ScreenTitle("explore", trailing = {
                Row(Modifier.height(34.dp).glass(RoundedCornerShape(17.dp)).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(if (s.offlineMode) c.sub else DwRed)); Spacer(Modifier.width(8.dp))
                    Label(if (s.offlineMode) "Offline" else "Online", color = c.fg)
                }
            })
            Spacer(Modifier.height(6.dp))
            Text("Free, legal music from open catalogues. Stream it, or save it for offline.", style = DwType.body(13), color = c.sub)
            Spacer(Modifier.height(16.dp))
        }
        if (s.offlineMode || !s.freeMusic) {
            item {
                EmptyState(
                    if (s.offlineMode) "You're offline" else "Free music is off",
                    if (s.offlineMode) "Switch to Online on Home to explore free music." else "Turn on Free music in Settings → Sources.",
                )
            }
            return@LazyColumn
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Chip("All", online.genre == null, { vm.loadOnline(null) }) }
                items(Audius.GENRES) { g -> Chip(g, online.genre == g, { vm.loadOnline(g) }) }
            }
            Spacer(Modifier.height(16.dp))
        }
        if (online.tracks.isNotEmpty()) item {
            Row(
                Modifier.fillMaxWidth().glass(RoundedCornerShape(30.dp)).clickable { vm.shuffle(online.tracks); nav.navigate(Routes.PLAYER) }.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Label("● Infinite mix", color = c.redText)
                    Spacer(Modifier.height(6.dp))
                    Text("Trending ${online.genre ?: "free music"}", style = DwType.body(24, FontWeight.Light), color = c.fg)
                    Text("${online.tracks.size} songs · tap to shuffle", style = DwType.body(12), color = c.sub)
                }
                Box(Modifier.size(52.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { DwIcon(R.drawable.ic_shuffle, Color.Black, 20.dp) }
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Trending free tracks", style = DwType.body(17, FontWeight.Medium), color = c.fg, modifier = Modifier.weight(1f))
                Label("CC & open licences")
            }
            Spacer(Modifier.height(6.dp))
        }
        when {
            online.loading -> item { Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = DwRed) } }
            online.error != null -> item { EmptyState("Can't load right now", online.error!! + " Tap to try again.", Modifier.clickable { vm.loadOnline(force = true) }) }
            else -> itemsIndexed(online.tracks, key = { _, t -> t.id }) { i, t ->
                TrackRow(
                    t, onClick = { vm.play(online.tracks, i) }, playing = player.track?.id == t.id,
                    subtitle = "${t.artist} · ${t.source.label}",
                    trailing = { DownloadButton(t, vm) },
                )
            }
        }
    }
}
