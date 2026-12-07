package app.dotwave.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.roundToInt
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

    Column(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        ScreenTitle("sound", nav)
        Spacer(Modifier.height(18.dp))
        SpeedPitch(s.speed, s.pitchSemitones, vm::setSpeed, vm::setPitch)
        Spacer(Modifier.height(16.dp))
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
            Modifier.fillMaxWidth().height(280.dp).glass(RoundedCornerShape(28.dp)).padding(vertical = 18.dp, horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            eq.bands.forEach { b -> BandSlider(b, eq.minLevel, eq.maxLevel, eq.enabled) { lvl -> AudioFx.setBand(b.index, lvl) } }
        }
        Spacer(Modifier.height(12.dp))
        Label("Drag a bar up or down. Changes are saved for every song.")
        Spacer(Modifier.height(24.dp))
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

/** Playback speed (0.5×–2×) and pitch (±6 semitones), saved for every song. */
@Composable
private fun SpeedPitch(speed: Float, pitch: Int, onSpeed: (Float) -> Unit, onPitch: (Int) -> Unit) {
    val c = LocalDw.current
    var sp by remember(speed) { mutableFloatStateOf(speed) }
    var pt by remember(pitch) { mutableFloatStateOf(pitch.toFloat()) }
    val colors = SliderDefaults.colors(
        thumbColor = c.fg, activeTrackColor = DwRed, inactiveTrackColor = c.dim,
        activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
    )
    Column(Modifier.fillMaxWidth().glass().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Speed", style = DwType.body(16, FontWeight.SemiBold), color = c.fg, modifier = Modifier.weight(1f))
            Text("%.2f×".format(sp), style = DwType.dot(22), color = c.fg)
        }
        Slider(sp, { sp = (Math.round(it * 20) / 20f) }, valueRange = .5f..2f, steps = 29, onValueChangeFinished = { onSpeed(sp) }, colors = colors)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(.75f, 1f, 1.25f, 1.5f).forEach { v -> Chip(if (v == 1f) "Normal" else "$v×", abs(sp - v) < .01f, { sp = v; onSpeed(v) }) }
        }
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Pitch", style = DwType.body(16, FontWeight.SemiBold), color = c.fg)
                Text("Higher or deeper voice, same speed", style = DwType.body(12), color = c.sub)
            }
            val p = pt.roundToInt()
            Text(if (p == 0) "0" else "%+d".format(p), style = DwType.dot(22), color = c.fg)
        }
        Slider(pt, { pt = it.roundToInt().toFloat() }, valueRange = -6f..6f, steps = 11, onValueChangeFinished = { onPitch(pt.roundToInt()) }, colors = colors)
        if (abs(sp - 1f) > .01f || pt.roundToInt() != 0) {
            Box(
                Modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).background(c.activeBg)
                    .clickable { sp = 1f; pt = 0f; onSpeed(1f); onPitch(0) }.padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Reset", style = DwType.body(13, FontWeight.SemiBold), color = c.activeFg) }
        }
    }
}
