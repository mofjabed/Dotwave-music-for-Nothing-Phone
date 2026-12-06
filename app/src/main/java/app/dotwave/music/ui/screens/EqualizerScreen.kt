package app.dotwave.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import app.dotwave.music.playback.AudioFx
import app.dotwave.music.playback.EqBand
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.components.Chip
import app.dotwave.music.ui.components.EmptyState
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.Toggle
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

@Composable
fun EqualizerScreen(vm: MainViewModel, nav: NavHostController) {
    val c = LocalDw.current
    val eq by AudioFx.state.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 22.dp)) {
        ScreenTitle("sound", nav)
        Spacer(Modifier.height(18.dp))
        if (!eq.available) {
            EmptyState("Equalizer starts with playback", "Play any song, then come back here to shape the sound.")
            return@Column
        }
        Row(Modifier.fillMaxWidth().glass().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Equalizer", style = DwType.body(16, FontWeight.SemiBold), color = c.fg)
                Text(if (eq.enabled) "On · ${s.eqPreset}" else "Off", style = DwType.body(12), color = c.sub)
            }
            Toggle(eq.enabled, { AudioFx.setEnabled(it); vm.saveEq() }, "Equalizer")
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AudioFx.presetNames.forEach { name -> Chip(name, s.eqPreset == name, { vm.saveEqPreset(name) }) }
        }
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth().height(300.dp).glass(RoundedCornerShape(28.dp)).padding(vertical = 18.dp, horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            eq.bands.forEach { b -> BandSlider(b, eq.minLevel, eq.maxLevel, eq.enabled) { lvl -> AudioFx.setBand(b.index, lvl) } }
        }
        Spacer(Modifier.height(12.dp))
        Label("Drag a bar up or down. Changes are saved for every song.")
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { vm.saveEq() } }
}

@Composable
private fun BandSlider(b: EqBand, min: Int, max: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    val c = LocalDw.current
    val frac = ((b.level - min).toFloat() / (max - min)).coerceIn(0f, 1f)
    Column(Modifier.fillMaxHeight().width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label("%+d".format(b.level / 100), color = c.fg)
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.weight(1f).width(36.dp).pointerInput(min, max) {
                detectVerticalDragGestures { change, _ ->
                    val f = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                    onChange((min + f * (max - min)).toInt())
                }
            },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(Modifier.fillMaxHeight().width(6.dp).clip(CircleShape).background(c.dim))
            Box(Modifier.fillMaxHeight(frac).width(6.dp).clip(CircleShape).background(if (enabled) DwRed else c.sub))
            Box(Modifier.fillMaxHeight(frac).width(36.dp), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.size(22.dp).clip(CircleShape).background(c.fg))
            }
        }
        Spacer(Modifier.height(8.dp))
        val hz = b.centerHz
        Label(if (hz >= 1000) "${hz / 1000}k" else "$hz")
    }
}
