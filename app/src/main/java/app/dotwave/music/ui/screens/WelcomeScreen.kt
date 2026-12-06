package app.dotwave.music.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dotwave.music.ui.MainViewModel
import app.dotwave.music.ui.components.DotMark
import app.dotwave.music.ui.components.Label
import app.dotwave.music.ui.components.glass
import app.dotwave.music.ui.theme.DwRed
import app.dotwave.music.ui.theme.DwRedSoft
import app.dotwave.music.ui.theme.DwType
import app.dotwave.music.ui.theme.LocalDw

@Composable
fun WelcomeScreen(vm: MainViewModel, onDone: () -> Unit) {
    val c = LocalDw.current
    val s by vm.settings.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf(s.userName) }
    val perms = remember {
        buildList {
            add(if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.refreshPhone(); vm.setOnboarded(); onDone()
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(48.dp))
        Ripple { DotMark(118.dp) }
        Spacer(Modifier.height(18.dp))
        Text("dotwave", style = DwType.dot(52), color = c.fg)
        Spacer(Modifier.height(8.dp))
        Text("Every song you love.\nOnline or off.", style = DwType.body(19, FontWeight.Light), color = c.fg.copy(alpha = .85f), textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        Label("Pick your sources · change anytime")
        Spacer(Modifier.height(12.dp))
        SourceOption("01", "My music", "Offline · phone + downloads", s.phoneMusic) { vm.setPhoneMusic(it) }
        Spacer(Modifier.height(10.dp))
        SourceOption("02", "Free music", "Online · stream free songs", s.freeMusic) { vm.setFreeMusic(it) }
        Spacer(Modifier.height(10.dp))
        SourceOption("03", "Spotify", "Optional · open your Spotify app", s.spotify) { vm.setSpotify(it) }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().height(52.dp).glass(RoundedCornerShape(26.dp)).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Label("Name", modifier = Modifier.width(54.dp))
            BasicTextField(
                value = name, onValueChange = { name = it.take(24) }, singleLine = true,
                textStyle = DwType.body(15).copy(color = c.fg), cursorBrush = SolidColor(DwRed),
                modifier = Modifier.weight(1f),
                decorationBox = { inner -> Box { if (name.isEmpty()) Text("Optional", style = DwType.body(15), color = c.sub); inner() } },
            )
        }
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(29.dp)).background(DwRed)
                .clickable(role = Role.Button) { vm.setUserName(name); launcher.launch(perms) },
            contentAlignment = Alignment.Center,
        ) { Text("Start listening  →", style = DwType.body(16, FontWeight.SemiBold), color = Color.White) }
        Spacer(Modifier.height(12.dp))
        Label("No account needed · works offline", color = c.sub)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Ripple(content: @Composable () -> Unit) {
    val t = rememberInfiniteTransition(label = "ripple")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3000), RepeatMode.Restart), label = "p")
    Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
        listOf(0f, .33f, .66f).forEach { off ->
            val f = (p + off) % 1f
            Canvas(Modifier.size(150.dp).scale(.6f + f).graphicsLayer { alpha = (1f - f) * .9f }) {
                drawCircle(DwRedSoft.copy(alpha = .55f), size.minDimension / 2 - 2f, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 7f))))
            }
        }
        content()
    }
}

@Composable
private fun SourceOption(n: String, title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalDw.current
    val shape = RoundedCornerShape(20.dp)
    val m = if (on) Modifier.clip(shape).background(Color.White) else Modifier.glass(shape)
    Row(
        m.fillMaxWidth().height(62.dp).clickable(role = Role.Checkbox) { onChange(!on) }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(if (on) DwRed else c.dim), contentAlignment = Alignment.Center) {
            Text(n, style = DwType.dot(13), color = Color.White)
        }
        Column {
            Text(title, style = DwType.body(14, FontWeight.SemiBold), color = if (on) Color.Black else c.fg)
            Text(sub, style = DwType.body(11), color = if (on) Color.Black.copy(alpha = .7f) else c.sub)
        }
    }
}
