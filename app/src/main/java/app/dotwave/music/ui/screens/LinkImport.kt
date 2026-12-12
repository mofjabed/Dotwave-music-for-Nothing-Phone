package app.dotwave.music.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import app.dotwave.music.R
import app.dotwave.music.data.online.LinkResult
import app.dotwave.music.data.online.LinkedSongs
import app.dotwave.music.model.formatDuration
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.Routes
import app.dotwave.music.ui.components.Artwork
import app.dotwave.music.ui.components.DotLoader
import app.dotwave.music.ui.components.DwIcon
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

internal const val LINK_SITES = "Audius · Jamendo · Archive.org · FMA"
private const val SITES = LINK_SITES

/** "Add from link" card on the Downloads page. */
@Composable
fun LinkCard(vm: MainViewModel) {
    val c = LocalDw.current
    val state by vm.link.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(26.dp)).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(c.dim), contentAlignment = Alignment.Center) {
                DwIcon(R.drawable.ic_link, c.fg, 18.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Add from link", style = DwType.body(17, FontWeight.SemiBold), color = c.fg)
                Text("Free songs that artists let you download", style = DwType.body(12), color = c.sub)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.line).border(1.dp, c.line, RoundedCornerShape(18.dp))
                .padding(start = 14.dp, end = 6.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
                if (state.text.isEmpty()) Text("Paste a song or album link", style = DwType.body(14), color = c.sub)
                BasicTextField(
                    state.text, vm::setLinkText, singleLine = true,
                    textStyle = DwType.body(14).copy(color = c.fg), cursorBrush = SolidColor(DwRed),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { focus.clearFocus(); vm.resolveLink() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                state.loading -> Box(Modifier.width(76.dp), contentAlignment = Alignment.Center) { DotLoader(dots = 4, dot = 5.dp) }
                state.text.isBlank() -> SmallButton("Paste", filled = false) {
                    val t = clipboard.getText()?.text?.trim().orEmpty()
                    if (t.isEmpty()) vm.toast("Nothing copied yet") else { vm.setLinkText(t); vm.resolveLink(t) }
                }
                else -> SmallButton("Find", filled = true) { focus.clearFocus(); vm.resolveLink() }
            }
        }
        Spacer(Modifier.height(10.dp))
        Label(SITES)
    }
}

@Composable
private fun SmallButton(text: String, filled: Boolean, onClick: () -> Unit) {
    val c = LocalDw.current
    Box(
        Modifier.clip(RoundedCornerShape(14.dp)).background(if (filled) DwRed else c.activeBg).clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = DwType.body(13, FontWeight.SemiBold), color = if (filled) Color.White else c.activeFg) }
}

@Composable
private fun WideButton(text: String, icon: Int?, filled: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalDw.current
    val shape = RoundedCornerShape(20.dp)
    val bg = when { !enabled -> c.dim; filled -> DwRed; else -> Color.Transparent }
    Row(
        Modifier.fillMaxWidth().height(52.dp).clip(shape).background(bg)
            .then(if (filled || !enabled) Modifier else Modifier.border(1.dp, c.glassBorder, shape))
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (filled && enabled) Color.White else if (enabled) c.fg else c.sub
        if (icon != null) { DwIcon(icon, fg, 18.dp); Spacer(Modifier.width(8.dp)) }
        Text(text, style = DwType.body(15, FontWeight.SemiBold), color = fg)
    }
}

/** The sheet that shows what a link holds. Shown whenever there is a result. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkSheet(vm: MainViewModel, nav: NavHostController) {
    val state by vm.link.collectAsStateWithLifecycle()
    val result = state.result ?: return
    val c = LocalDw.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = vm::closeLink, sheetState = sheet,
        containerColor = c.tile, contentColor = c.fg,
        dragHandle = { Box(Modifier.padding(top = 10.dp).size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(c.fg.copy(alpha = .2f))) },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 16.dp)) {
            when (result) {
                is LinkResult.Found -> if (result.songs.single) SingleSong(vm, result) else Collection(vm, result)
                is LinkResult.Blocked -> Blocked(vm, result)
                LinkResult.NeedsJamendoKey -> Message(
                    "Jamendo needs a key", "Add your free Jamendo key in Sources, then paste the link again.",
                    "Open Sources",
                ) { vm.closeLink(); nav.navigate(Routes.SOURCES) }
                is LinkResult.Unsupported -> Message(
                    "Dotwave can't read this site", "${result.host} isn't one of the free music sites. Links from $SITES work.",
                    "Close", vm::closeLink,
                )
                is LinkResult.Failed -> Message("Couldn't open this link", result.message, "Try again") { vm.resolveLink() }
            }
        }
    }
}

@Composable
private fun FoundTag(site: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(DwRed))
        Spacer(Modifier.width(6.dp))
        Label("Found on $site")
    }
}

@Composable
private fun SingleSong(vm: MainViewModel, r: LinkResult.Found) {
    val c = LocalDw.current
    val t = r.songs.tracks.first()
    val saved by vm.downloads.collectAsStateWithLifecycle()
    val active by vm.activeDownloads.collectAsStateWithLifecycle()
    val isSaved = saved.any { it.id == t.id }
    FoundTag(r.site)
    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Artwork(t, 88.dp, radius = 18.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(t.title, style = DwType.body(18, FontWeight.SemiBold), color = c.fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(t.artist, style = DwType.body(13), color = c.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            val size = r.songs.sizes[t.id]?.formatBytes()
            Label(listOfNotNull(t.durationMs.takeIf { it > 0 }?.formatDuration(), t.album.ifBlank { null }, size).joinToString(" · "))
        }
    }
    Spacer(Modifier.height(16.dp))
    if (t.downloadable) LicenceBox("Artist allows download", "${r.songs.licence ?: "Free download"} · free to keep on this phone", ok = true)
    else LicenceBox("Artist turned downloads off", "You can still play it here", ok = false)
    Spacer(Modifier.height(16.dp))
    when {
        isSaved -> WideButton("Saved", R.drawable.ic_check, filled = false, enabled = false) {}
        t.id in active -> WideButton("Saving…", R.drawable.ic_download, filled = false, enabled = false) {}
        t.downloadable -> WideButton("Download", R.drawable.ic_download, filled = true) { vm.downloadLinked(listOf(t), r.site) }
    }
    if (isSaved || t.id in active || t.downloadable) Spacer(Modifier.height(10.dp))
    WideButton("Play now", R.drawable.ic_play, filled = !t.downloadable && !isSaved) { vm.play(listOf(t)); vm.closeLink() }
    if (t.downloadable && !isSaved) { Spacer(Modifier.height(12.dp)); Note("Saved songs show in Downloads and play offline.") }
}

@Composable
private fun Note(text: String) = Text(text, style = DwType.body(12), color = LocalDw.current.sub)

@Composable
private fun LicenceBox(title: String, text: String, ok: Boolean) {
    val c = LocalDw.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.line).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(if (ok) DwRed else c.dim),
            contentAlignment = Alignment.Center,
        ) { DwIcon(if (ok) R.drawable.ic_check else R.drawable.ic_close, Color.White, 13.dp) }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = DwType.body(14, FontWeight.SemiBold), color = c.fg)
            Text(text, style = DwType.body(12), color = c.sub)
        }
    }
}

@Composable
private fun Collection(vm: MainViewModel, r: LinkResult.Found) {
    val c = LocalDw.current
    val songs: LinkedSongs = r.songs
    val saved by vm.downloads.collectAsStateWithLifecycle()
    val savedIds = remember(saved) { saved.map { it.id }.toSet() }
    val selectable = remember(songs, savedIds) { songs.tracks.filter { it.downloadable && it.id !in savedIds }.map { it.id }.toSet() }
    var picked by remember(songs) { mutableStateOf(selectable) }
    FoundTag(r.site)
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Artwork(songs.tracks.firstOrNull()?.copy(artworkUrl = songs.artworkUrl ?: songs.tracks.firstOrNull()?.artworkUrl), 64.dp, radius = 16.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(songs.title, style = DwType.body(17, FontWeight.SemiBold), color = c.fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${songs.owner} · ${songs.tracks.size} songs", style = DwType.body(12), color = c.sub, maxLines = 1)
        }
        Box(Modifier.size(44.dp).clip(CircleShape).background(c.activeBg).clickable { vm.play(songs.tracks); vm.closeLink() }, contentAlignment = Alignment.Center) {
            DwIcon(R.drawable.ic_play, c.activeFg, 18.dp, "Play all")
        }
    }
    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        val bytes = picked.sumOf { songs.sizes[it] ?: 0L }
        Label("${picked.size} of ${songs.tracks.size} selected" + (if (bytes > 0) " · ${bytes.formatBytes()}" else ""), Modifier.weight(1f))
        if (selectable.isNotEmpty()) Label(
            if (picked.size == selectable.size) "Clear" else "Select all", color = c.fg,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { picked = if (picked.size == selectable.size) emptySet() else selectable }.padding(6.dp),
        )
    }
    Spacer(Modifier.height(6.dp))
    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
        itemsIndexed(songs.tracks, key = { _, t -> t.id }) { i, t ->
            val isSaved = t.id in savedIds
            val can = t.id in selectable
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .clickable { if (can) picked = if (t.id in picked) picked - t.id else picked + t.id else { vm.play(songs.tracks, i); vm.closeLink() } }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CheckDot(checked = isSaved || t.id in picked, enabled = can)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.title, style = DwType.body(14, FontWeight.Medium), color = if (can || isSaved) c.fg else c.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val note = when { isSaved -> "Saved"; !t.downloadable -> "Play only"; else -> null }
                    Text(listOfNotNull(t.artist, t.durationMs.takeIf { it > 0 }?.formatDuration(), note).joinToString(" · "), style = DwType.body(12), color = c.sub, maxLines = 1)
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    if (selectable.isEmpty()) {
        if (songs.tracks.any { it.downloadable }) LicenceBox("Already saved", "Every free song here is on this phone", ok = true)
        else LicenceBox("Artist turned downloads off", "You can still play these songs here", ok = false)
        Spacer(Modifier.height(10.dp))
        WideButton("Play all", R.drawable.ic_play, filled = true) { vm.play(songs.tracks); vm.closeLink() }
    } else {
        val chosen = songs.tracks.filter { it.id in picked }
        WideButton(
            if (chosen.size == 1) "Download 1 song" else "Download ${chosen.size} songs", R.drawable.ic_download,
            filled = true, enabled = chosen.isNotEmpty(),
        ) { vm.downloadLinked(chosen, r.site) }
        Spacer(Modifier.height(12.dp))
        Note(listOfNotNull(songs.licence, "You can keep using the app while it saves.").joinToString(" · "))
    }
}

@Composable
private fun CheckDot(checked: Boolean, enabled: Boolean) {
    val c = LocalDw.current
    Box(
        Modifier.size(22.dp).clip(CircleShape)
            .background(if (checked) (if (enabled) DwRed else c.dim) else Color.Transparent)
            .then(if (checked) Modifier else Modifier.border(1.5.dp, if (enabled) c.sub else c.dim, CircleShape)),
        contentAlignment = Alignment.Center,
    ) { if (checked) DwIcon(R.drawable.ic_check, Color.White, 13.dp) }
}

@Composable
private fun Blocked(vm: MainViewModel, r: LinkResult.Blocked) {
    val c = LocalDw.current
    val ctx = LocalContext.current
    Box(Modifier.size(52.dp).clip(CircleShape).background(DwRed.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
        DwIcon(R.drawable.ic_close, DwRed, 22.dp)
    }
    Spacer(Modifier.height(14.dp))
    Text("Dotwave can't save this song", style = DwType.body(19, FontWeight.SemiBold), color = c.fg)
    Spacer(Modifier.height(6.dp))
    Text(r.url, style = DwType.body(12), color = c.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(12.dp))
    Text(
        "Songs on ${r.service} are protected. Only ${r.service} can play or save them, so Dotwave won't copy them.",
        style = DwType.body(13), color = c.sub,
    )
    Spacer(Modifier.height(18.dp))
    WideButton("Open in ${r.service}", null, filled = true) { openExternally(ctx, r.url, r.appPackage); vm.closeLink() }
    Spacer(Modifier.height(10.dp))
    WideButton("Close", null, filled = false, onClick = vm::closeLink)
}

@Composable
private fun Message(title: String, body: String, action: String, onAction: () -> Unit) {
    val c = LocalDw.current
    Text(title, style = DwType.body(19, FontWeight.SemiBold), color = c.fg)
    Spacer(Modifier.height(8.dp))
    Text(body, style = DwType.body(13), color = c.sub)
    Spacer(Modifier.height(18.dp))
    WideButton(action, null, filled = true, onClick = onAction)
}

/** Opens [url] in the service's own app when it's installed, otherwise in the browser. */
private fun openExternally(ctx: Context, url: String, pkg: String?) {
    val view = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        ctx.startActivity(if (pkg != null) Intent(view).setPackage(pkg) else view)
    } catch (_: ActivityNotFoundException) {
        runCatching { ctx.startActivity(view) }
    }
}

/** Small preview shown in Search when the query is a link. */
@Composable
fun LinkSearchCard(vm: MainViewModel, text: String) {
    val c = LocalDw.current
    val state by vm.link.collectAsStateWithLifecycle()
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp)).clickable(enabled = !state.loading) { vm.setLinkText(text); vm.resolveLink(text) }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(c.dim), contentAlignment = Alignment.Center) { DwIcon(R.drawable.ic_link, c.fg, 18.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Open this link", style = DwType.body(15, FontWeight.SemiBold), color = c.fg)
            Text(text, style = DwType.body(12), color = c.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (state.loading && state.text == text.trim()) DotLoader(dots = 4, dot = 5.dp)
        else DwIcon(R.drawable.ic_download, c.fg, 18.dp)
    }
}
