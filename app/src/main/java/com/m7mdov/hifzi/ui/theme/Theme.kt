package com.m7mdov.hifzi.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import com.m7mdov.hifzi.R

/** لوحة ألوان إسلامية: الخلفية والإجراء الأساسي وكرات الضوء. النصوص والمواد ثابتة حسب دليل التصميم. */
@Immutable
data class IslamicPalette(
    val id: String,
    val nameAr: String,
    val bg: Color,
    val accent: Color,
    val accent2: Color,
    val accentInk: Color,
    val accentDeep: Color,
    val orb1: Color,
    val orb2: Color,
    val orb3: Color,
) {
    val accentSoft: Color get() = accent.copy(alpha = 0.16f)
    val accentLine: Color get() = accent.copy(alpha = 0.38f)
}

object IslamicPalettes {
    val Noor = IslamicPalette(
        "noor", "ذهب نور",
        bg = Color(0xFF0B0B0D), accent = Color(0xFFD4AF37), accent2 = Color(0xFFE9C96A),
        accentInk = Color(0xFF1A1405), accentDeep = Color(0xFFB8901F),
        orb1 = Color(0xFFD4AF37), orb2 = Color(0xFF1F6F5C), orb3 = Color(0xFF3B2A7A),
    )
    val Emerald = IslamicPalette(
        "emerald", "زمرد المدينة",
        bg = Color(0xFF07110E), accent = Color(0xFF3CC49A), accent2 = Color(0xFF7FE0BF),
        accentInk = Color(0xFF03140E), accentDeep = Color(0xFF1F8A68),
        orb1 = Color(0xFF1F6F5C), orb2 = Color(0xFFD4AF37), orb3 = Color(0xFF0E3B4A),
    )
    val Turquoise = IslamicPalette(
        "turquoise", "فيروز أصفهان",
        bg = Color(0xFF061018), accent = Color(0xFF35B8C8), accent2 = Color(0xFF86DCE6),
        accentInk = Color(0xFF031418), accentDeep = Color(0xFF1C7F8C),
        orb1 = Color(0xFF0E6E8C), orb2 = Color(0xFFD4AF37), orb3 = Color(0xFF2B3A7A),
    )
    val Ruby = IslamicPalette(
        "ruby", "ياقوت قرطبة",
        bg = Color(0xFF120A0B), accent = Color(0xFFDB8A5E), accent2 = Color(0xFFF2B892),
        accentInk = Color(0xFF1C0B05), accentDeep = Color(0xFFA9553A),
        orb1 = Color(0xFF8A2E2E), orb2 = Color(0xFFD4AF37), orb3 = Color(0xFF3B2A7A),
    )

    val all: List<IslamicPalette> = listOf(Noor, Emerald, Turquoise, Ruby)
    fun byId(id: String?): IslamicPalette = all.firstOrNull { it.id == id } ?: Noor
}

object Hx {
    val Ivory = Color(0xFFF5F5F0)
    val T2 = Ivory.copy(alpha = 0.68f)
    val T3 = Ivory.copy(alpha = 0.44f)
    val Sep = Color.White.copy(alpha = 0.08f)
    val Frost = Color(0xA818181B)
    val Glass = Color(0x851E1E22)
    val SheetGlass = Color(0xC71A1A1E)
}

@Immutable
data class ReadingMode(val name: String, val paper: Color, val ink: Color, val frame: Color)

val ReadingModes = listOf(
    ReadingMode("ليلي", Color(0xFF121214), Color(0xFFEDE7D9), Color(0x73D4AF37)),
    ReadingMode("ورقي", Color(0xFFF1E6CC), Color(0xFF2A2016), Color(0x808C641E)),
    ReadingMode("فاتح", Color(0xFFFBFAF6), Color(0xFF151515), Color(0x73A0781E)),
)

object Fonts {
    val Quran = FontFamily(Font(R.font.amiri_quran))
    val Amiri = FontFamily(Font(R.font.amiri_bold, FontWeight.Bold))
    val Ui = FontFamily(
        Font(R.font.tajawal_regular, FontWeight.Normal),
        Font(R.font.tajawal_medium, FontWeight.Medium),
        Font(R.font.tajawal_bold, FontWeight.Bold),
        Font(R.font.tajawal_extrabold, FontWeight.ExtraBold),
    )
}

val LocalPalette = staticCompositionLocalOf { IslamicPalettes.Noor }

@Composable
fun HifziTheme(palette: IslamicPalette, content: @Composable () -> Unit) {
    val scheme = remember(palette) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.accentInk,
            secondary = palette.accent2,
            background = palette.bg,
            onBackground = Hx.Ivory,
            surface = Color(0xFF18181B),
            onSurface = Hx.Ivory,
            onSurfaceVariant = Hx.T2,
        )
    }
    val base = MaterialTheme.typography
    val typography = remember(base) {
        base.copy(
            bodyLarge = base.bodyLarge.merge(TextStyle(fontFamily = Fonts.Ui)),
            bodyMedium = base.bodyMedium.merge(TextStyle(fontFamily = Fonts.Ui)),
            bodySmall = base.bodySmall.merge(TextStyle(fontFamily = Fonts.Ui)),
            labelLarge = base.labelLarge.merge(TextStyle(fontFamily = Fonts.Ui)),
            titleMedium = base.titleMedium.merge(TextStyle(fontFamily = Fonts.Ui)),
        )
    }
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalLayoutDirection provides LayoutDirection.Rtl,
    ) {
        MaterialTheme(colorScheme = scheme, typography = typography) {
            CompositionLocalProvider(LocalContentColor provides Hx.Ivory, content = content)
        }
    }
}
