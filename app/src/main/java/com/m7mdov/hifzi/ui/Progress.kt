package com.m7mdov.hifzi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m7mdov.hifzi.ui.theme.LocalPalette

object ProgressStyle {
    const val CAPSULE = 0
    const val RING = 1
    const val SEGMENTS = 2
    const val ARCH = 3
    val names = listOf("كبسولة", "حلقة", "مقاطع", "قوس")
    fun isRound(style: Int) = style == RING || style == ARCH
}

/**
 * شريط التقدم بأشكاله الأربعة. القيمة المتحركة تُقرأ داخل الرسم فقط.
 * يمتلئ بنابض smooth، ومن اليمين للشمال.
 */
@Composable
fun ProgressView(
    style: Int,
    progress: Float,
    modifier: Modifier = Modifier,
    ringSize: Dp = 132.dp,
    center: (@Composable BoxScope.() -> Unit)? = null,
) {
    val p = LocalPalette.current
    val anim = remember { Animatable(0f) }
    LaunchedEffect(progress) { anim.animateTo(progress.coerceIn(0f, 1f), Motion.smooth()) }
    val track = Color.White.copy(alpha = 0.09f)
    val gold = remember(p) { listOf(p.accent2, p.accentDeep) }

    when (style) {
        ProgressStyle.RING, ProgressStyle.ARCH -> {
            val arch = style == ProgressStyle.ARCH
            Box(modifier.size(ringSize, if (arch) ringSize * 0.62f else ringSize), contentAlignment = if (arch) Alignment.BottomCenter else Alignment.Center) {
                Canvas(Modifier.matchParentSize()) {
                    val sw = (ringSize.toPx() * 0.085f).coerceAtLeast(4.dp.toPx())
                    val d = size.width - sw
                    val tl = Offset(sw / 2f, sw / 2f)
                    val arcSize = Size(d, d)
                    val brush = Brush.linearGradient(gold, Offset(size.width, 0f), Offset(0f, size.width))
                    val v = anim.value
                    if (arch) {
                        drawArc(track, 180f, 180f, false, tl, arcSize, style = Stroke(sw, cap = StrokeCap.Round))
                        if (v > 0f) drawArc(brush, 0f, -180f * v, false, tl, arcSize, style = Stroke(sw, cap = StrokeCap.Round))
                    } else {
                        drawArc(track, 0f, 360f, false, tl, arcSize, style = Stroke(sw))
                        if (v > 0f) drawArc(brush, -90f, -360f * v, false, tl, arcSize, style = Stroke(sw, cap = StrokeCap.Round))
                    }
                }
                center?.invoke(this)
            }
        }
        ProgressStyle.SEGMENTS -> {
            Canvas(modifier.fillMaxWidth().height(14.dp)) {
                val n = 10
                val gap = 5.dp.toPx()
                val w = (size.width - gap * (n - 1)) / n
                val h = size.height
                val r = CornerRadius(h / 2f)
                val v = anim.value
                for (i in 0 until n) {
                    val x = size.width - (i + 1) * w - i * gap
                    drawRoundRect(track, Offset(x, 0f), Size(w, h), r)
                    val f = (v * n - i).coerceIn(0f, 1f)
                    if (f > 0f) drawRoundRect(Brush.horizontalGradient(gold), Offset(x + w * (1f - f), 0f), Size(w * f, h), r)
                }
            }
        }
        else -> {
            Canvas(modifier.fillMaxWidth().height(14.dp)) {
                val h = size.height
                val r = CornerRadius(h / 2f)
                drawRoundRect(track, cornerRadius = r)
                val wv = size.width * anim.value
                if (wv > 0.5f) {
                    drawRoundRect(
                        Brush.horizontalGradient(gold.reversed(), startX = size.width - wv, endX = size.width),
                        Offset(size.width - wv, 0f), Size(wv, h), r,
                    )
                    drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(size.width - wv + h / 2f, h * 0.18f), Size((wv - h).coerceAtLeast(0f), h * 0.22f), CornerRadius(h))
                }
            }
        }
    }
}
