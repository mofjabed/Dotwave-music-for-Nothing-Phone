package app.dotwave.music.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import app.dotwave.music.R
import app.dotwave.music.model.Track
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.components.DwIcon
import app.dotwave.music.ui.components.RoundButton
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

/** Download / saved / progress indicator for a row. Hidden when the licence doesn't allow saving. */
@Composable
fun DownloadButton(track: Track, vm: MainViewModel) {
    val c = LocalDw.current
    val active by vm.activeDownloads.collectAsStateWithLifecycle()
    val downloads by vm.downloads.collectAsStateWithLifecycle()
    val saved = track.isOffline || downloads.any { it.id == track.id }
    val prog = active[track.id]
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(enabled = !saved && track.downloadable) {
        if (prog != null) vm.cancelDownload(track.id) else vm.download(track)
    }, contentAlignment = Alignment.Center) {
        when {
            saved -> DwIcon(R.drawable.ic_check, c.fg, 18.dp, "Saved offline")
            prog != null -> CircularProgressIndicator(progress = { prog.progress }, color = DwRed, trackColor = c.dim, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            track.downloadable -> DwIcon(R.drawable.ic_download, c.fg, 18.dp, "Download")
            else -> {}
        }
    }
}

@Composable
fun LikeButton(track: Track, vm: MainViewModel, size: Int = 18) {
    val c = LocalDw.current
    val liked by vm.likedIds.collectAsStateWithLifecycle()
    val on = track.id in liked
    Box(Modifier.size(40.dp).clip(CircleShape).clickable { vm.toggleLike(track) }, contentAlignment = Alignment.Center) {
        DwIcon(if (on) R.drawable.ic_heart_fill else R.drawable.ic_heart, if (on) c.redText else c.sub, size.dp, if (on) "Unlike" else "Like")
    }
}

@Composable
fun ScreenTitle(title: String, nav: NavHostController? = null, trailing: @Composable (() -> Unit)? = null) {
    val c = LocalDw.current
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (nav != null) { RoundButton(R.drawable.ic_back, "Back", { nav.popBackStack() }); Spacer(Modifier.width(12.dp)) }
        Text(title, style = DwType.dot(36), color = c.fg, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

fun Long.formatBytes(): String = when {
    this >= 1L shl 30 -> "%.1f GB".format(this / (1L shl 30).toDouble())
    this >= 1L shl 20 -> "%.0f MB".format(this / (1L shl 20).toDouble())
    else -> "%.0f KB".format(this / 1024.0)
}
