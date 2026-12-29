package com.m7mdov.hifzi.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.Ayah
import com.m7mdov.hifzi.data.ar
import com.m7mdov.hifzi.ui.theme.Fonts

private const val AYAH_TAG = "ayah"

/** علامة نهاية الآية ﴿١٢﴾ — حرف عادي داخل السطر. */
fun ayahMarker(number: Int): String = "\uFD3F" + number.ar() + "\uFD3E"

/**
 * نص قرآني متدفق: رقم الآية جزء من السطر نفسه، فمستحيل يغطي الكلام.
 * - مسافة غير قابلة للكسر قبل الرقم عشان ما ينزلش لوحده في سطر.
 * - ارتفاع سطر 2.15 مع حشوة الخط عشان التشكيل ما يتقصّش.
 * - النص يتجهز مرة واحدة ويتحفظ (remember).
 */
@Composable
fun AyahText(
    ayat: List<Ayah>,
    textColor: Color,
    markerColor: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 24.sp,
    lineHeightFactor: Float = 2.15f,
    highlightedKey: Long? = null,
    highlightColor: Color = Color.Transparent,
    textAlign: TextAlign = TextAlign.Justify,
    onAyahTap: ((Ayah) -> Unit)? = null,
    onAyahLongPress: ((Ayah) -> Unit)? = null,
) {
    val byKey = remember(ayat) { ayat.associateBy { it.key } }
    val annotated: AnnotatedString = remember(ayat, markerColor, highlightedKey, highlightColor, fontSize) {
        buildAnnotatedString {
            ayat.forEachIndexed { i, a ->
                val start = length
                val hl = highlightedKey == a.key
                if (hl) pushStyle(SpanStyle(background = highlightColor))
                append(a.text)
                append('\u00A0')
                withStyle(SpanStyle(color = markerColor, fontSize = fontSize * 0.82f)) {
                    append(ayahMarker(a.number))
                }
                if (hl) pop()
                addStringAnnotation(AYAH_TAG, a.key.toString(), start, length)
                if (i != ayat.lastIndex) append(' ')
            }
        }
    }
    val style = remember(fontSize, textColor, textAlign, lineHeightFactor) {
        TextStyle(
            fontFamily = Fonts.Quran,
            fontSize = fontSize,
            color = textColor,
            textAlign = textAlign,
            textDirection = TextDirection.Rtl,
            lineHeight = fontSize * lineHeightFactor,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            platformStyle = PlatformTextStyle(includeFontPadding = true),
        )
    }

    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val tap by rememberUpdatedState(onAyahTap)
    val longPress by rememberUpdatedState(onAyahLongPress)

    fun ayahAt(pos: Offset): Ayah? {
        val l = layout ?: return null
        val offset = l.getOffsetForPosition(pos)
        val key = annotated.getStringAnnotations(AYAH_TAG, offset, offset).firstOrNull()?.item
        return key?.toLongOrNull()?.let { byKey[it] }
    }

    val gestures = if (onAyahTap == null && onAyahLongPress == null) Modifier else Modifier.pointerInput(annotated) {
        detectTapGestures(
            onTap = { pos -> tap?.let { cb -> ayahAt(pos)?.let(cb) } },
            onLongPress = { pos -> longPress?.let { cb -> ayahAt(pos)?.let(cb) } },
        )
    }

    Text(text = annotated, style = style, modifier = modifier.then(gestures), onTextLayout = { layout = it })
}
