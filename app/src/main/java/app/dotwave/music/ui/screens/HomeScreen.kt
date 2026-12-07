package app.dotwave.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import app.dotwave.music.data.online.Audius
import app.dotwave.music.model.Track
import app.dotwave.music.model.formatDuration
import app.dotwave.music.ui.BottomChromePadding
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.Routes
import app.dotwave.music.ui.navigateToTab
import app.dotwave.music.ui.components.Artwork
import app.dotwave.music.ui.components.DotArt
import app.dotwave.music.ui.components.DotMark
import app.dotwave.music.ui.components.DwIcon
import app.dotwave.music.ui.components.EmptyState
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.SectionHeader
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(vm: MainViewModel, nav: NavHostController) {
    val c = LocalDw.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val player by vm.playerUi.collectAsStateWithLifecycle()
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val phone by vm.phone.collectAsStateWithLifecycle()
    val liked by vm.liked.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val off = s.offlineMode
    val offlineAll = remember2(downloads, phone) { (downloads + phone).distinctBy { it.id } }

    LaunchedEffect(off, s.freeMusic) { if (!off) vm.loadOnline() }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            DotMark(40.dp)
            Spacer(Modifier.width(6.dp))
            Text("dotwave", style = DwType.dot(30), color = c.fg, modifier = Modifier.weight(1f))
            Box(
                Modifier.size(44.dp).glass(CircleShape).clickable(role = Role.Button, onClickLabel = "Settings") { nav.navigate(Routes.SETTINGS) },
                contentAlignment = Alignment.Center,
            ) { Text(s.userName.take(1).uppercase().ifEmpty { "·" }, style = DwType.dot(18), color = c.fg) }
        }

        Spacer(Modifier.height(18.dp))
        Label(SimpleDateFormat("EEE · d MMM", Locale.getDefault()).format(Date()) + " · " + if (off) "No internet needed" else "All sources on")
        Spacer(Modifier.height(6.dp))
        Text(greeting() + if (s.userName.isNotBlank()) ", ${s.userName}" else "", style = DwType.body(28, FontWeight.Light), color = c.fg)

        UpdateCard(vm, Modifier.padding(top = 16.dp))
        Spacer(Modifier.height(16.dp))
        Segmented(off, offlineAll.size) { vm.setOffline(it) }

        Spacer(Modifier.height(14.dp))
        val current = player.track ?: recent.firstOrNull()
        if (!off) {
            Hero(
                seed = current?.id ?: "dotwave", tag = if (current != null) "Continue listening" else "Start here",
                title = current?.title ?: "Free music, ready to play",
                sub = current?.let { "${it.artist} · ${it.durationMs.formatDuration()}" } ?: "Trending on open catalogues",
                cta = if (player.track != null && player.isPlaying) "Playing" else "Resume", icon = R.drawable.ic_play, track = current,
            ) {
                when {
                    player.track != null -> { if (!player.isPlaying) vm.player.toggle(); nav.navigate(Routes.PLAYER) }
                    recent.isNotEmpty() -> { vm.play(recent, 0); nav.navigate(Routes.PLAYER) }
                    online.tracks.isNotEmpty() -> { vm.play(online.tracks, 0); nav.navigate(Routes.PLAYER) }
                }
            }
        } else {
            Hero(
                seed = "offline-mix", tag = "Ready offline", title = "Offline mix",
                sub = "${offlineAll.size} songs · on this phone", cta = "Shuffle downloads", icon = R.drawable.ic_shuffle, track = null,
            ) { if (offlineAll.isNotEmpty()) { vm.shuffle(offlineAll); nav.navigate(Routes.PLAYER) } }
        }

        Spacer(Modifier.height(22.dp))
        val dlRow = if (downloads.isNotEmpty()) downloads else phone
        val showingPhone = downloads.isEmpty() && phone.isNotEmpty()
        SectionHeader(
            if (showingPhone) "On this phone" else "Your downloads", action = "See all",
            onAction = { if (showingPhone) navigateToTab(nav, Routes.LIBRARY) else nav.navigate(Routes.DOWNLOADS) },
        )
        Spacer(Modifier.height(12.dp))
        if (dlRow.isEmpty()) {
            EmptyState("Nothing saved yet", if (off) "Turn Online on and tap download on a free song." else "Tap the download icon on any free song in Explore.")
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                dlRow.take(4).forEachIndexed { i, t ->
                    Column(Modifier.weight(1f).clickable { vm.play(dlRow, i) }) {
                        Artwork(t, 72.dp, 20.dp, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(7.dp))
                        Text(t.title, style = DwType.body(12, FontWeight.Medium), color = c.fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Label(t.source.label, size = 8)
                    }
                }
                repeat(4 - dlRow.take(4).size) { Spacer(Modifier.weight(1f)) }
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionHeader(if (off) "Offline mixes" else "Made for you", action = if (off) "Tap to shuffle" else "Genres")
        Spacer(Modifier.height(10.dp))
        if (off) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MixPill("Liked", c.fg, Modifier.weight(1f)) { liked.filter { it.isOffline }.takeIf { it.isNotEmpty() }?.let { vm.shuffle(it); nav.navigate(Routes.PLAYER) } }
                MixPill("Downloads", DwRed, Modifier.weight(1f)) { if (downloads.isNotEmpty()) { vm.shuffle(downloads); nav.navigate(Routes.PLAYER) } }
                MixPill("Phone", c.fg, Modifier.weight(1f)) { if (phone.isNotEmpty()) { vm.shuffle(phone); nav.navigate(Routes.PLAYER) } }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Audius.GENRES) { g ->
                    MixPill(g, if (g == online.genre) DwRed else c.fg) { vm.loadOnline(g); navigateToTab(nav, Routes.EXPLORE) }
                }
            }
        }
        Spacer(Modifier.height(BottomChromePadding))
    }
}

@Composable
private fun <T> remember2(a: Any?, b: Any?, calc: () -> T): T = androidx.compose.runtime.remember(a, b) { calc() }

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Late night"
}

@Composable
private fun Segmented(offline: Boolean, count: Int, onChange: (Boolean) -> Unit) {
    val c = LocalDw.current
    Row(Modifier.fillMaxWidth().height(46.dp).glass(RoundedCornerShape(23.dp)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(false to "Online", true to "Offline · $count").forEach { (v, label) ->
            val sel = v == offline
            Row(
                Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(19.dp)).background(if (sel) c.activeBg else Color.Transparent)
                    .clickable(role = Role.Tab) { onChange(v) },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!v) Box(Modifier.size(7.dp).clip(CircleShape).background(DwRed)) else DwIcon(R.drawable.ic_download, if (sel) c.activeFg else c.sub, 14.dp)
                Spacer(Modifier.width(8.dp))
                Text(label, style = DwType.body(13, FontWeight.SemiBold), color = if (sel) c.activeFg else c.sub)
            }
        }
    }
}

@Composable
private fun Hero(seed: String, tag: String, title: String, sub: String, cta: String, icon: Int, track: Track?, onClick: () -> Unit) {
    val c = LocalDw.current
    Row(
        Modifier.fillMaxWidth().height(168.dp).glass(RoundedCornerShape(30.dp)).clickable(onClick = onClick).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (track?.artworkUrl != null) Artwork(track, 108.dp, 22.dp) else DotArt(seed, Modifier.size(105.dp), cells = 9)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(c.redText)); Spacer(Modifier.width(6.dp)); Label(tag, color = c.redText)
            }
            Spacer(Modifier.height(8.dp))
            Text(title, style = DwType.body(22), color = c.fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(sub, style = DwType.body(12), color = c.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(DwRed), contentAlignment = Alignment.Center) { DwIcon(icon, Color.White, 18.dp) }
                Spacer(Modifier.width(10.dp))
                Label(cta)
            }
        }
    }
}

@Composable
private fun MixPill(text: String, dot: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = LocalDw.current
    Row(
        modifier.height(44.dp).glass(RoundedCornerShape(22.dp)).clickable(onClick = onClick).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(dot)); Spacer(Modifier.width(7.dp))
        Text(text, style = DwType.body(13, FontWeight.Medium), color = c.fg, maxLines = 1)
    }
}
