package com.m7mdov.hifzi.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.Quran
import com.m7mdov.hifzi.data.Store
import com.m7mdov.hifzi.data.ar
import kotlin.math.PI
import kotlin.math.sin

val ProgressStyles = listOf("شريط زجاجي", "حلقة ذهبية", "موجة سائلة", "نقاط السور", "مراحل")

fun pct(f: Float): String = "${(f * 100).toInt().ar()}٪"

/** شريط التقدم بأشكاله الخمسة — الشكل بيتغير من الإعدادات أو من زر "غيّر الشكل" */
@Composable
fun ProgressView(style: Int, fraction: Float, modifier: Modifier = Modifier, animate: Boolean = true) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(900, easing = FastOutSlowInEasing), label = "p")
    when (style) {
        1 -> RingProgress(f, modifier)
        2 -> WaveProgress(f, modifier, animate)
        3 -> DotsProgress(modifier)
        4 -> StepsProgress(f, modifier)
        else -> BarProgress(f, modifier, animate)
    }
}

@Composable
fun BarProgress(f: Float, modifier: Modifier = Modifier, animate: Boolean = true) {
    val shimmer = if (animate) {
        val inf = rememberInfiniteTransition(label = "sh")
        val v by inf.animateFloat(-1f, 2f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "v"); v
    } else -2f
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(22.dp).glass(CircleShape, GlassVariant.Clear, elevation = 0.dp)) {
            val r = CornerRadius(size.height / 2)
            val w = (size.width * f).coerceAtLeast(if (f > 0) size.height else 0f)
            // في العربي الشريط بيتملى من اليمين
            val left = size.width - w
            drawRoundRect(Brush.horizontalGradient(listOf(C.Gold, C.GoldSoft, C.Gold), startX = left, endX = size.width),
                Offset(left, 0f), Size(w, size.height), r)
            drawRoundRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(.45f), Color.Transparent),
                startX = size.width * shimmer - 80f, endX = size.width * shimmer + 80f), Offset(left, 0f), Size(w, size.height), r)
            drawRoundRect(Color.White.copy(.25f), Offset(left + 6f, 3f), Size((w - 12f).coerceAtLeast(0f), size.height * .3f), r)
        }
        Spacer(Modifier.height(6.dp))
        Text(pct(f), color = C.GoldSoft, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun RingProgress(f: Float, modifier: Modifier = Modifier, size: Int = 150, label: String? = null) {
    Box(modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            val st = this.size.minDimension * .11f
            drawArc(Color.White.copy(.08f), 0f, 360f, false, style = Stroke(st, cap = StrokeCap.Round))
            drawArc(Brush.sweepGradient(listOf(C.Gold, C.GoldSoft, C.Burgundy, C.Gold)), -90f, 360f * f, false,
                style = Stroke(st, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(pct(f), color = Color.White, fontSize = (size / 5).sp, fontWeight = FontWeight.Bold)
            if (label != null) Text(label, color = C.Muted, fontSize = 11.sp)
        }
    }
}

@Composable
fun WaveProgress(f: Float, modifier: Modifier = Modifier, animate: Boolean = true) {
    val ph = if (animate) {
        val inf = rememberInfiniteTransition(label = "w")
        val v by inf.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(3000, easing = LinearEasing)), label = "ph"); v
    } else 0f
    Box(modifier.size(150.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().clip(CircleShape).glass(CircleShape, GlassVariant.Clear, elevation = 0.dp)) {
            val h = size.height; val w = size.width
            val level = h * (1 - f)
            for (layer in 0..1) {
                val path = Path().apply {
                    moveTo(0f, h)
                    var x = 0f
                    while (x <= w) {
                        val y = level + sin((x / w) * 2 * PI.toFloat() * 1.5f + ph + layer * 1.6f) * h * .035f
                        lineTo(x, y); x += 6f
                    }
                    lineTo(w, h); close()
                }
                drawPath(path, Brush.verticalGradient(
                    if (layer == 0) listOf(C.Burgundy.copy(.8f), C.Burgundy) else listOf(C.GoldSoft.copy(.85f), C.Gold.copy(.9f)),
                    startY = level, endY = h))
            }
        }
        Text(pct(f), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
    }
}

/** ١١٤ نقطة = ١١٤ سورة بترتيب الخطة (من الأقصر للأطول) */
@Composable
fun DotsProgress(modifier: Modifier = Modifier) {
    Store.version.intValue
    val order = Quran.planOrder
    val states = order.map { n -> Store.memorized(n).toFloat() / Quran.surah(n).ayahs }
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
            val cols = 19; val rows = 6
            val cw = size.width / cols; val ch = size.height / rows
            val r = minOf(cw, ch) * .36f
            states.forEachIndexed { i, v ->
                val c = i % cols; val rr = i / cols
                val cx = size.width - (c + .5f) * cw  // من اليمين
                val cy = (rr + .5f) * ch
                drawCircle(Color.White.copy(.09f), r, Offset(cx, cy))
                if (v > 0f) drawArc(if (v >= 1f) C.Gold else C.GoldSoft.copy(.8f), -90f, 360f * v, true,
                    Offset(cx - r, cy - r), Size(2 * r, 2 * r))
                if (v >= 1f) drawCircle(Color.White.copy(.35f), r * .35f, Offset(cx - r * .3f, cy - r * .3f))
            }
        }
        Text("${Store.completedSurahs().ar()} من ١١٤ سورة · ${pct(Store.overallFraction())}", color = C.GoldSoft, fontSize = 13.sp)
    }
}

@Composable
fun StepsProgress(f: Float, modifier: Modifier = Modifier) {
    val steps = 30 // ٣٠ مرحلة زي عدد الأجزاء
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(46.dp)) {
            val gap = 4f
            val w = (size.width - gap * (steps - 1)) / steps
            val filled = f * steps
            for (i in 0 until steps) {
                val x = size.width - (i + 1) * w - i * gap
                val hgt = size.height * (.45f + .55f * (i + 1) / steps)
                val y = size.height - hgt
                drawRoundRect(Color.White.copy(.08f), Offset(x, y), Size(w, hgt), CornerRadius(w / 2))
                val part = (filled - i).coerceIn(0f, 1f)
                if (part > 0) drawRoundRect(Brush.verticalGradient(listOf(C.GoldSoft, C.Gold, C.Burgundy), startY = y, endY = size.height),
                    Offset(x, y + hgt * (1 - part)), Size(w, hgt * part), CornerRadius(w / 2))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("${pct(f)} · المرحلة ${((f * steps).toInt() + 1).coerceAtMost(steps).ar()} من ٣٠", color = C.GoldSoft, fontSize = 13.sp)
    }
}
