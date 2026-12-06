package app.dotwave.music.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.dotwave.music.R
import app.dotwave.music.data.ThemeMode

val DwRed = Color(0xFFD71921)
val DwRedSoft = Color(0xFFFF4D55)
val DwInk = Color(0xFF050505)
val DwPaper = Color(0xFFEFEEE9)

@Immutable
data class DwColors(
    val dark: Boolean,
    val bg: Color,
    val fg: Color,
    val sub: Color,
    val dim: Color,
    val line: Color,
    val glassTop: Color,
    val glassBottom: Color,
    val glassBorder: Color,
    val navBg: Color,
    val activeBg: Color,
    val activeFg: Color,
    val redText: Color,
    val tile: Color,
)

private val Dark = DwColors(
    dark = true, bg = DwInk, fg = Color.White, sub = Color(0xFFA8A8A8), dim = Color(0x29FFFFFF),
    line = Color(0x14FFFFFF), glassTop = Color(0x1FFFFFFF), glassBottom = Color(0x08FFFFFF),
    glassBorder = Color(0x24FFFFFF), navBg = Color(0xE6121212), activeBg = Color.White, activeFg = Color.Black,
    redText = DwRedSoft, tile = Color(0xFF141414),
)
private val Light = DwColors(
    dark = false, bg = DwPaper, fg = Color(0xFF0A0A0A), sub = Color(0xFF6B6B6B), dim = Color(0x1F000000),
    line = Color(0x14000000), glassTop = Color(0xD1FFFFFF), glassBottom = Color(0x6BFFFFFF),
    glassBorder = Color(0xE6FFFFFF), navBg = Color(0xEBFFFFFF), activeBg = Color(0xFF0A0A0A), activeFg = Color.White,
    redText = Color(0xFFC8141C), tile = Color.White,
)

val LocalDw = staticCompositionLocalOf { Dark }

@OptIn(ExperimentalTextApi::class)
object DwFonts {
    val doto = FontFamily(
        Font(R.font.doto, FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(900))),
        Font(R.font.doto, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    )
    val inter = FontFamily(
        Font(R.font.inter_tight, FontWeight.Light, variationSettings = FontVariation.Settings(FontVariation.weight(300))),
        Font(R.font.inter_tight, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
        Font(R.font.inter_tight, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
        Font(R.font.inter_tight, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    )
    val mono = FontFamily(Font(R.font.space_mono, FontWeight.Normal), Font(R.font.space_mono_bold, FontWeight.Bold))
}

object DwType {
    fun dot(size: Int) = TextStyle(fontFamily = DwFonts.doto, fontWeight = FontWeight.Black, fontSize = size.sp, lineHeight = (size * 1.0).sp)
    fun label(size: Int = 9) = TextStyle(fontFamily = DwFonts.mono, fontSize = size.sp, letterSpacing = (size * 0.14).sp)
    fun body(size: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = DwFonts.inter, fontSize = size.sp, fontWeight = weight)
}

@Composable
fun DotwaveTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.DARK -> true; ThemeMode.LIGHT -> false }
    val c = if (dark) Dark else Light
    val scheme = if (dark) darkColorScheme(primary = DwRed, background = DwInk, surface = DwInk, onBackground = Color.White, onSurface = Color.White)
    else lightColorScheme(primary = DwRed, background = DwPaper, surface = DwPaper, onBackground = Color(0xFF0A0A0A), onSurface = Color(0xFF0A0A0A))
    CompositionLocalProvider(LocalDw provides c) {
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, content = content)
    }
}
