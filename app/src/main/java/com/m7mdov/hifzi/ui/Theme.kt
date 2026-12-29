package com.m7mdov.hifzi.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** ألوان رملية هادية: خلفية بيج دافية + بني للأزرار + ذهبي بني للعناوين (مريحة للعين) */
@Immutable data class Palette(
    val isDark: Boolean,
    val bg: Color, val surface: Color, val surface2: Color, val stroke: Color,
    val text: Color, val text2: Color, val text3: Color,
    val title: Color,          // عناوين ذهبي بني
    val button: Color, val onButton: Color,
    val accent: Color,         // أخضر علامات الآيات والتقدم
    val accentSoft: Color,
    val wird: Color, val glassTint: Color, val glassSolid: Color, val danger: Color
)

val LightPalette = Palette(
    false, bg = Color(0xFFF6DFBF), surface = Color(0xFFFAE9D3), surface2 = Color(0xFFEFD5B2), stroke = Color(0xFFD8BF9C),
    text = Color(0xFF3A3027), text2 = Color(0xFF64574A), text3 = Color(0xFF85776A),
    title = Color(0xFF86661F), button = Color(0xFF6F6455), onButton = Color(0xFFFFF8EE),
    accent = Color(0xFF4E7A2A), accentSoft = Color(0xFFCFE3B4),
    wird = Color(0x40C9A15B), glassTint = Color(0x99FAE9D3), glassSolid = Color(0xF2F8E4C8), danger = Color(0xFFB3261E)
)
val DarkPalette = Palette(
    true, bg = Color(0xFF1B1713), surface = Color(0xFF26201A), surface2 = Color(0xFF302820), stroke = Color(0xFF4A3F33),
    text = Color(0xFFF0E4D0), text2 = Color(0xFFC7B9A4), text3 = Color(0xFF9E917F),
    title = Color(0xFFDDBB72), button = Color(0xFFCDBDA4), onButton = Color(0xFF1B1713),
    accent = Color(0xFF9CCB75), accentSoft = Color(0xFF34452A),
    wird = Color(0x3DDDBB72), glassTint = Color(0x9926201A), glassSolid = Color(0xF2282119), danger = Color(0xFFF2B8B5)
)
val LocalPalette = staticCompositionLocalOf { LightPalette }

/** ألوان ورقة المصحف: أبيض · كريمي · أسود */
@Immutable data class Paper(val bg: Color, val ink: Color, val frame: Color)
val Papers = listOf(
    Paper(Color(0xFFFFFDF8), Color(0xFF151515), Color(0xFFE3DCCD)),
    Paper(Color(0xFFFBF3E3), Color(0xFF1A140E), Color(0xFFD9C6A3)),
    Paper(Color(0xFF101010), Color(0xFFEDE6D8), Color(0xFF3A342C))
)
val PaperSwatches = listOf(Color(0xFFFFFDF8), Color(0xFFDCCBA8), Color(0xFF101010))

/** سلّم خطوط أبل — الأوزان من Regular وطالع */
object T {
    val largeTitle = TextStyle(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold)
    val title2 = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
    val title3 = TextStyle(fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
    val headline = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
    val body = TextStyle(fontSize = 17.sp, lineHeight = 26.sp)
    val bodyBold = TextStyle(fontSize = 17.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
    val callout = TextStyle(fontSize = 16.sp, lineHeight = 23.sp)
    val subhead = TextStyle(fontSize = 15.sp, lineHeight = 21.sp)
    val footnote = TextStyle(fontSize = 13.sp, lineHeight = 18.sp)
    val caption = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun HifziTheme(theme: String, content: @Composable () -> Unit) {
    val dark = when (theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val p = if (dark) DarkPalette else LightPalette
    val cs = if (dark) darkColorScheme(primary = p.button, onPrimary = p.onButton, background = p.bg, surface = p.surface, onSurface = p.text, onBackground = p.text, surfaceContainerLow = p.surface)
             else lightColorScheme(primary = p.button, onPrimary = p.onButton, background = p.bg, surface = p.surface, onSurface = p.text, onBackground = p.text, surfaceContainerLow = p.surface)
    CompositionLocalProvider(LocalPalette provides p) { MaterialTheme(colorScheme = cs, content = content) }
}
