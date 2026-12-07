package app.dotwave.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import app.dotwave.music.BuildConfig
import app.dotwave.music.R
import app.dotwave.music.data.StreamQuality
import app.dotwave.music.data.ThemeMode
import app.dotwave.music.data.UpdateState
import app.dotwave.music.ui.BottomChromePadding
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.Routes
import app.dotwave.music.ui.components.Chip
import app.dotwave.music.ui.components.DwIcon
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.Toggle
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

@Composable
fun SettingsScreen(vm: MainViewModel, nav: NavHostController) {
    val c = LocalDw.current
    val s by vm.settings.collectAsStateWithLifecycle()
    var name by rememberSaveable(s.userName) { mutableStateOf(s.userName) }
    var storage by remember { mutableLongStateOf(0L) }
    var about by remember { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val open: (String) -> Unit = { url ->
        runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
    }
    LaunchedEffect(Unit) { storage = vm.storageBytes() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        ScreenTitle("settings", nav)
        Spacer(Modifier.height(18.dp))

        Group("You") {
            Label("Your name")
            Spacer(Modifier.height(6.dp))
            BasicTextField(
                name, { name = it.take(24); vm.setUserName(name.trim()) },
                textStyle = DwType.body(18, FontWeight.Medium).copy(color = c.fg),
                cursorBrush = SolidColor(DwRed), singleLine = true, modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner -> if (name.isEmpty()) Text("Add your name", style = DwType.body(18), color = c.sub); inner() },
            )
        }

        Group("Look") {
            Label("Theme")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Dark", s.theme == ThemeMode.DARK, { vm.setTheme(ThemeMode.DARK) })
                Chip("Light", s.theme == ThemeMode.LIGHT, { vm.setTheme(ThemeMode.LIGHT) })
                Chip("System", s.theme == ThemeMode.SYSTEM, { vm.setTheme(ThemeMode.SYSTEM) })
            }
        }

        Group("Listening") {
            SwitchRow("Offline mode", "Only play songs saved on this phone", s.offlineMode, vm::setOffline)
            Divider()
            Label("Streaming quality")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("High", s.quality == StreamQuality.HIGH, { vm.setQuality(StreamQuality.HIGH) })
                Chip("Data saver", s.quality == StreamQuality.DATA_SAVER, { vm.setQuality(StreamQuality.DATA_SAVER) })
            }
            Divider()
            Label("Sleep timer length")
            Spacer(Modifier.height(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 45, 60, 90).forEach { m -> Chip("$m min", s.sleepMinutes == m, { vm.setSleepMinutes(m) }) }
            }
            Divider()
            LinkRow("Equalizer", if (s.eqEnabled) "On · ${s.eqPreset}" else "Off") { nav.navigate(Routes.EQ) }
        }

        Group("Music sources") {
            LinkRow("Sources", "Phone music, free music, Spotify") { nav.navigate(Routes.SOURCES) }
            Divider()
            LinkRow("Downloads", "${storage.formatBytes()} used on this phone") { nav.navigate(Routes.DOWNLOADS) }
        }

        Group("Nothing Phone") {
            SwitchRow("Glyph light sync", "Remember my choice for Glyph sync", s.glyphSync, vm::setGlyph)
            Spacer(Modifier.height(6.dp))
            Text(
                "The back lights do not flash yet. That needs Nothing's Glyph Developer Kit and an API key, which this version does not include.",
                style = DwType.body(12), color = c.sub,
            )
        }

        Group("App updates") {
            val up by vm.update.collectAsStateWithLifecycle()
            val status = when (val u = up) {
                UpdateState.Checking -> "Checking…"
                UpdateState.UpToDate -> "You have the newest version"
                is UpdateState.Available -> "Version ${u.update.versionName} is ready"
                is UpdateState.Downloading -> "Downloading ${u.update.versionName} · ${(u.progress * 100).toInt()}%"
                is UpdateState.ReadyToInstall -> "Ready to install ${u.update.versionName}"
                is UpdateState.Failed -> u.message
                UpdateState.Idle -> "Updates come from GitHub Releases"
            }
            LinkRow("Check for updates", status) {
                when (val u = up) {
                    is UpdateState.Available -> vm.downloadUpdate(u.update)
                    is UpdateState.ReadyToInstall -> vm.installUpdate()
                    is UpdateState.Downloading -> {}
                    else -> vm.checkUpdate()
                }
            }
        }

        Group("About") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                app.dotwave.music.ui.components.DotMark(44.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("dotwave", style = DwType.dot(26), color = c.fg)
                    Text("Made by ${BuildConfig.DEVELOPER}", style = DwType.body(13, FontWeight.Medium), color = c.fg)
                }
            }
            Divider()
            InfoRow("Version", BuildConfig.VERSION_NAME)
            InfoRow("Build", "#${BuildConfig.VERSION_CODE} · ${BuildConfig.BUILD_DATE}")
            InfoRow("Commit", BuildConfig.GIT_SHA)
            Divider()
            LinkRow("Source code", "github.com/${BuildConfig.DEVELOPER}") { open(BuildConfig.REPO_URL) }
            Divider()
            LinkRow("Report a problem", "Open an issue on GitHub") { open(BuildConfig.REPO_URL + "/issues") }
            Divider()
            LinkRow("Licenses", "Open-source software and fonts used") { about = true }
            Spacer(Modifier.height(12.dp))
            Text("© 2026 ${BuildConfig.DEVELOPER}. All rights reserved.", style = DwType.body(12), color = c.sub)
        }
        Spacer(Modifier.height(BottomChromePadding))
    }

    if (about) AlertDialog(
        onDismissRequest = { about = false },
        confirmButton = { TextButton({ about = false }) { Text("Close") } },
        title = { Text("Licenses") },
        text = {
            Text(
                "Dotwave uses AndroidX, Jetpack Compose, Media3 (ExoPlayer), Room, DataStore, Kotlin and kotlinx libraries, OkHttp and Coil, " +
                    "all under the Apache License 2.0.\n\nFonts: Doto, Inter Tight and Space Mono, under the SIL Open Font License 1.1.\n\n" +
                    "Music: Audius and Jamendo catalogues, under each artist's own license. Lyrics: LRCLIB.\n\nFull texts are in THIRD_PARTY_NOTICES.md in the project.",
            )
        },
    )
}

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Label(title, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
    Column(Modifier.fillMaxWidth().glass().padding(16.dp), content = content)
    Spacer(Modifier.height(20.dp))
}

@Composable
private fun Divider() {
    val c = LocalDw.current
    Spacer(Modifier.height(12.dp))
    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun InfoRow(title: String, value: String) {
    val c = LocalDw.current
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = DwType.body(14), color = c.sub, modifier = Modifier.weight(1f))
        Text(value, style = DwType.label(11), color = c.fg)
    }
}

@Composable
fun SwitchRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalDw.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = DwType.body(15, FontWeight.Medium), color = c.fg)
            Text(sub, style = DwType.body(12), color = c.sub)
        }
        Spacer(Modifier.width(12.dp))
        Toggle(checked, onChange, title)
    }
}

@Composable
fun LinkRow(title: String, sub: String, onClick: () -> Unit) {
    val c = LocalDw.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = DwType.body(15, FontWeight.Medium), color = c.fg)
            Text(sub, style = DwType.body(12), color = c.sub)
        }
        DwIcon(R.drawable.ic_chevron_right, c.sub, 18.dp)
    }
}
