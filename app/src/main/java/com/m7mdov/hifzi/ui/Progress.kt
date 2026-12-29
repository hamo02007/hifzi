package com.m7mdov.hifzi.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m7mdov.hifzi.data.Quran
import com.m7mdov.hifzi.data.ar
import kotlin.math.roundToInt

val ProgressStyles = listOf("شريط", "حلقة", "نقاط السور", "مراحل")
fun pct(f: Float) = "٪${(f * 100).roundToInt().ar()}"

@Composable
fun ProgressView(style: Int, fraction: Float, memorized: List<Int>, modifier: Modifier = Modifier) {
    val motion = LocalGlass.current.motion
    val f = animateFloatAsState(fraction, if (motion) tween(600) else tween(0), label = "pf")
    when (style) {
        1 -> Box(modifier, contentAlignment = Alignment.Center) { Ring(f, 130.dp) }
        2 -> Dots(memorized, modifier)
        3 -> Steps(f, modifier)
        else -> Bar(f, modifier)
    }
}

/** القراءة في مرحلة الرسم بس (State) عشان الأنيميشن ما يعملش recomposition */
@Composable
fun Bar(f: State<Float>, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(10.dp)) {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(p.surface2, cornerRadius = r)
            val w = size.width * f.value.coerceIn(0f, 1f)
            if (w > 0) drawRoundRect(p.button, topLeft = Offset(size.width - w, 0f), size = Size(w, size.height), cornerRadius = r)
        }
        Spacer(Modifier.height(6.dp))
        Text(pct(f.value), style = T.footnote, color = p.text2)
    }
}

@Composable
fun Ring(f: State<Float>, size: Dp, showText: Boolean = true) {
    val p = LocalPalette.current
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = this.size.minDimension * .09f; val inset = sw / 2
            val tl = Offset(inset, inset); val s = Size(this.size.width - sw, this.size.height - sw)
            drawArc(p.surface2, 0f, 360f, false, tl, s, style = Stroke(sw))
            drawArc(p.button, -90f, 360f * f.value.coerceIn(0f, 1f), false, tl, s, style = Stroke(sw, cap = StrokeCap.Round))
        }
        if (showText) Text(pct(f.value), style = if (size > 100.dp) T.title2 else T.headline, color = p.text)
    }
}

@Composable
fun Dots(memorized: List<Int>, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val order = Quran.planOrder
    Canvas(modifier.fillMaxWidth().height(90.dp)) {
        val cols = 19; val rows = 6
        val cw = size.width / cols; val ch = size.height / rows; val r = minOf(cw, ch) * .34f
        order.forEachIndexed { i, n ->
            val c = cols - 1 - i % cols; val row = i / cols
            val s = Quran.surahs.getOrNull(n - 1) ?: return@forEachIndexed
            val fr = memorized[n - 1].toFloat() / s.ayahs
            val center = Offset(c * cw + cw / 2, row * ch + ch / 2)
            drawCircle(p.surface2, r, center)
            if (fr > 0f) drawCircle(p.button.copy(alpha = .35f + .65f * fr), r * (if (fr >= 1f) 1f else .7f), center)
        }
    }
}

@Composable
fun Steps(f: State<Float>, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val labels = listOf("البداية", "الربع", "النصف", "ثلاثة أرباع", "الختام")
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(26.dp)) {
            val y = size.height / 2; val n = labels.size
            drawLine(p.surface2, Offset(0f, y), Offset(size.width, y), 6.dp.toPx(), StrokeCap.Round)
            drawLine(p.button, Offset(size.width, y), Offset(size.width * (1 - f.value), y), 6.dp.toPx(), StrokeCap.Round)
            for (i in 0 until n) {
                val x = size.width - size.width * i / (n - 1); val reached = f.value >= i / (n - 1f) - 1e-4f
                drawCircle(if (reached) p.button else p.surface2, 9.dp.toPx(), Offset(x, y))
                drawCircle(p.surface, 4.dp.toPx(), Offset(x, y))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { labels.forEach { Text(it, style = T.caption, color = p.text3) } }
    }
}
