package app.dotwave.music.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import app.dotwave.music.R
import app.dotwave.music.ui.BottomChromePadding
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.components.DwIcon
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

private const val SPOTIFY = "com.spotify.music"

private val audioPermission =
    if (android.os.Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_AUDIO else android.Manifest.permission.READ_EXTERNAL_STORAGE

private fun granted(ctx: android.content.Context) =
    androidx.core.content.ContextCompat.checkSelfPermission(ctx, audioPermission) == android.content.pm.PackageManager.PERMISSION_GRANTED

@Composable
fun SourcesScreen(vm: MainViewModel, nav: NavHostController) {
    val c = LocalDw.current
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    val phone by vm.phone.collectAsStateWithLifecycle()
    var key by rememberSaveable(s.jamendoClientId) { mutableStateOf(s.jamendoClientId) }
    var hasAudio by remember { mutableStateOf(granted(ctx)) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    val askAudio = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { ok -> hasAudio = ok; if (ok) { askedOnce = false; vm.refreshPhone() } }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        hasAudio = granted(ctx); if (hasAudio) vm.refreshPhone()
        onPauseOrDispose { }
    }
    val spotifyInstalled = remember { runCatching { ctx.packageManager.getPackageInfo(SPOTIFY, 0); true }.getOrDefault(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        ScreenTitle("sources", nav)
        Spacer(Modifier.height(6.dp))
        Text("Choose where your music comes from. Everything here is legal and free.", style = DwType.body(14), color = c.sub)
        Spacer(Modifier.height(20.dp))

        Card(R.drawable.ic_phone) {
            SwitchRow("My music", if (hasAudio) "${phone.size} songs found on this phone" else "Dotwave can't see your music yet", s.phoneMusic, { vm.setPhoneMusic(it); if (it) vm.refreshPhone() })
            if (s.phoneMusic && !hasAudio) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Allow music access to play songs saved on this phone.", style = DwType.body(12), color = c.sub, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Pill(if (askedOnce) "Open settings" else "Allow") {
                        if (askedOnce) runCatching {
                            ctx.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
                        } else { askedOnce = true; askAudio.launch(audioPermission) }
                    }
                }
            }
        }

        Card(R.drawable.ic_globe) {
            SwitchRow("Free music online", "Stream songs that artists share for free", s.freeMusic, vm::setFreeMusic)
            if (s.freeMusic) {
                Spacer(Modifier.height(14.dp))
                SwitchRow("Audius", "Independent artists. Works right away.", s.audius, vm::setAudius)
                Spacer(Modifier.height(14.dp))
                SwitchRow("Jamendo", "Creative Commons music. Needs a free key.", s.jamendo, vm::setJamendo)
                if (s.jamendo) {
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.tile).padding(12.dp)) {
                        BasicTextField(
                            key, { key = it.trim().take(64) },
                            textStyle = DwType.label(12).copy(color = c.fg), cursorBrush = SolidColor(DwRed), singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner -> if (key.isEmpty()) Text("PASTE JAMENDO CLIENT ID", style = DwType.label(12), color = c.sub); inner() },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Get one free at devportal.jamendo.com",
                            style = DwType.body(12), color = c.sub, modifier = Modifier.weight(1f)
                                .clickable { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://devportal.jamendo.com"))) },
                        )
                        if (key != s.jamendoClientId) Pill("Save") { vm.setJamendoId(key) }
                        else if (key.isNotEmpty()) Label("Saved", color = c.fg)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Songs download only when the artist allows it.", style = DwType.body(12), color = c.sub)
            }
        }

        Card(null, spotify = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Spotify", style = DwType.body(15, FontWeight.Medium), color = c.fg)
                    Text(if (spotifyInstalled) "Spotify app is installed" else "Spotify app is not installed", style = DwType.body(12), color = c.sub)
                }
                Pill(if (spotifyInstalled) "Open Spotify" else "Get Spotify") {
                    vm.setSpotify(true)
                    val i = ctx.packageManager.getLaunchIntentForPackage(SPOTIFY)
                        ?: Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$SPOTIFY"))
                    runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Spotify songs play in the Spotify app with your own account. Dotwave cannot download them. " +
                    "Controlling Spotify from inside Dotwave needs Spotify's developer SDK, which this version does not include yet.",
                style = DwType.body(12), color = c.sub,
            )
        }
        Spacer(Modifier.height(BottomChromePadding))
    }
}

@Composable
private fun Card(icon: Int?, spotify: Boolean = false, content: @Composable () -> Unit) {
    val c = LocalDw.current
    Row(Modifier.fillMaxWidth().glass().padding(16.dp)) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(c.tile), contentAlignment = Alignment.Center) {
            DwIcon(icon ?: R.drawable.ic_headphones, c.fg, 18.dp)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) { content() }
    }
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun Pill(text: String, onClick: () -> Unit) {
    val c = LocalDw.current
    Box(
        Modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).background(c.activeBg).clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = DwType.body(13, FontWeight.SemiBold), color = c.activeFg) }
}
