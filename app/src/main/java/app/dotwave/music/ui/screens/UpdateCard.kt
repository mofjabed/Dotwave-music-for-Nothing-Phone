package app.dotwave.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dotwave.music.R
import app.dotwave.music.data.UpdateState
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.components.DwIcon
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

/** Shown on Home when a newer Dotwave is on GitHub. Hidden otherwise. */
@Composable
fun UpdateCard(vm: MainViewModel, modifier: Modifier = Modifier) {
    val c = LocalDw.current
    val st by vm.update.collectAsStateWithLifecycle()
    val (update, sub, action, onAction) = when (val s = st) {
        is UpdateState.Available -> Quad(s.update, "New version ready" + if (s.update.sizeBytes > 0) " · ${s.update.sizeBytes.formatBytes()}" else "", "Update") { vm.downloadUpdate(s.update) }
        is UpdateState.Downloading -> Quad(s.update, "Downloading · ${(s.progress * 100).toInt()}%", null) {}
        is UpdateState.ReadyToInstall -> Quad(s.update, "Downloaded. Tap Install to finish.", "Install") { vm.installUpdate() }
        is UpdateState.Failed -> if (s.update != null) Quad(s.update, s.message, "Retry") { vm.downloadUpdate(s.update) } else return
        else -> return
    }
    Column(modifier.fillMaxWidth().glass().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(DwRed), contentAlignment = Alignment.Center) {
                DwIcon(R.drawable.ic_download, Color.White, 18.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Dotwave ${update.versionName}", style = DwType.body(15, FontWeight.SemiBold), color = c.fg)
                Text(sub, style = DwType.body(12), color = c.sub, maxLines = 1)
            }
            if (action != null) {
                Box(
                    Modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).background(c.activeBg).clickable(onClick = onAction).padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(action, style = DwType.body(13, FontWeight.SemiBold), color = c.activeFg) }
            }
            if (st is UpdateState.Available) {
                Spacer(Modifier.width(4.dp))
                Box(Modifier.size(34.dp).clip(CircleShape).clickable { vm.dismissUpdate() }, contentAlignment = Alignment.Center) {
                    DwIcon(R.drawable.ic_close, c.sub, 16.dp, "Later")
                }
            }
        }
        val s = st
        if (s is UpdateState.Downloading) {
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(c.dim)) {
                Box(Modifier.fillMaxWidth(s.progress).height(4.dp).clip(CircleShape).background(DwRed))
            }
        }
        if (s is UpdateState.Available && s.update.notes.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Label("Keeps your songs, downloads and settings")
        }
    }
}

private data class Quad(val u: app.dotwave.music.data.AppUpdate, val sub: String, val action: String?, val onAction: () -> Unit)
