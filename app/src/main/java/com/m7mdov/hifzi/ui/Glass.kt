package com.m7mdov.hifzi.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

// ======= الهوية: فخامة وهيبة — أسود / ذهبي / برغندي =======
object C {
    val Bg = Color(0xFF0B0B0D)
    val Card = Color(0xFF18181B)
    val Gold = Color(0xFFD4AF37)
    val GoldSoft = Color(0xFFF1D98A)
    val Burgundy = Color(0xFF7A1F33)
    val Ivory = Color(0xFFF5F5F0)
    val Muted = Color(0xFFA1A1AA)
    val Green = Color(0xFF34C759)
}

enum class GlassVariant { Regular, Clear, Tinted }

/**
 * زجاج سائل على طريقة iOS 26: طبقة شفافة + لمعة علوية (specular) + حافة متدرجة + ظل ناعم.
 * القاعدة من ملفات المهارات: الزجاج للطبقة العائمة (التنقل والأزرار والشيتات) مش للمحتوى نفسه.
 */
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(28.dp),
    variant: GlassVariant = GlassVariant.Regular,
    tint: Color = C.Gold,
    elevation: Dp = 10.dp
): Modifier = this
    .shadow(elevation, shape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
    .clip(shape)
    .background(
        when (variant) {
            GlassVariant.Regular -> Brush.verticalGradient(listOf(Color.White.copy(.16f), Color.White.copy(.06f)))
            GlassVariant.Clear -> Brush.verticalGradient(listOf(Color.White.copy(.09f), Color.White.copy(.02f)))
            GlassVariant.Tinted -> Brush.verticalGradient(listOf(tint.copy(.42f), tint.copy(.16f)))
        }
    )
    .drawBehind {
        // لمعة علوية زي انعكاس الضوء على الزجاج
        drawRect(
            Brush.verticalGradient(
                0f to Color.White.copy(.18f), .35f to Color.Transparent,
                startY = 0f, endY = size.height
            )
        )
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(.10f), Color.Transparent),
                center = Offset(size.width * .2f, 0f), radius = size.maxDimension * .6f),
            radius = size.maxDimension * .6f, center = Offset(size.width * .2f, 0f)
        )
    }
    .border(
        1.dp,
        Brush.linearGradient(listOf(Color.White.copy(.55f), Color.White.copy(.06f), Color.White.copy(.28f))),
        shape
    )

/** كارت المحتوى (مش زجاج كامل — للمحتوى ومقروئيته) */
fun Modifier.contentCard(shape: Shape = RoundedCornerShape(24.dp)): Modifier = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(Color(0xE61C1C20), Color(0xE6141417))))
    .border(1.dp, Brush.linearGradient(listOf(C.Gold.copy(.35f), Color.White.copy(.04f), C.Gold.copy(.15f))), shape)

/** زر زجاجي تفاعلي: بيتضغط وينضغط بنعومة (bouncy) زي .interactive() */
@Composable
fun GlassButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    prominent: Boolean = false,
    onClick: () -> Unit
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) .94f else 1f, spring<Float>(.45f, Spring.StiffnessMedium), label = "s")
    val haptic = LocalHapticFeedback.current
    Row(
        modifier
            .scale(sc)
            .glass(CircleShape, if (prominent) GlassVariant.Tinted else GlassVariant.Regular, elevation = 6.dp)
            .clickable(src, null) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) { Icon(icon, null, tint = if (prominent) Color.White else C.GoldSoft, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
fun GlassIconButton(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = C.GoldSoft, active: Boolean = false, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) .88f else 1f, spring<Float>(.4f, Spring.StiffnessMedium), label = "s")
    Box(
        modifier.size(44.dp).scale(sc)
            .glass(CircleShape, if (active) GlassVariant.Tinted else GlassVariant.Regular, elevation = 4.dp)
            .clickable(src, null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = if (active) Color.White else tint, modifier = Modifier.size(20.dp)) }
}

/** خلفية سائلة متحركة ببطء (خفيفة على المعالج) */
@Composable
fun LiquidBackground(reduceMotion: Boolean, content: @Composable BoxScope.() -> Unit) {
    val t = if (reduceMotion) 0.3f else {
        val inf = rememberInfiniteTransition(label = "bg")
        val v by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Reverse), label = "t")
        v
    }
    Box(
        Modifier.fillMaxSize().background(C.Bg).drawBehind {
            val w = size.width; val h = size.height
            fun blob(c: Color, x: Float, y: Float, r: Float) =
                drawCircle(Brush.radialGradient(listOf(c, Color.Transparent), Offset(x, y), r), r, Offset(x, y))
            blob(C.Burgundy.copy(.55f), w * (.15f + .25f * t), h * (.18f + .1f * t), w * .85f)
            blob(C.Gold.copy(.20f), w * (.95f - .3f * t), h * (.55f - .12f * t), w * .7f)
            blob(Color(0xFF3B0D18).copy(.7f), w * (.3f + .2f * t), h * (.95f - .1f * t), w * .9f)
        },
        content = content
    )
}

data class TabItem(val label: String, val icon: ImageVector)

/**
 * شريط تبويب زجاجي عائم — بيدعم الضغط والسحب: اسحب صباعك على الشريط والفقاعة الذهبية
 * بتتمدد وتمشي معاك (morphing) وتقف على أقرب تبويب بنطّة ناعمة.
 */
@Composable
fun GlassTabBar(items: List<TabItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var widthPx by remember { mutableIntStateOf(0) }
    val n = items.size
    val itemW = if (widthPx == 0) 0f else widthPx.toFloat() / n
    fun xOf(i: Int) = if (rtl) (n - 1 - i) * itemW else i * itemW
    var dragX by remember { mutableStateOf<Float?>(null) }
    val target = dragX ?: xOf(selected)
    val x by animateFloatAsState(target, if (dragX != null) spring<Float>(1f, Spring.StiffnessHigh) else spring<Float>(.62f, 380f), label = "x")
    val stretch by animateFloatAsState(if (dragX != null) 1.18f else 1f, spring<Float>(.5f, 300f), label = "st")
    val hover = dragX?.let { d -> val vi = ((d + itemW / 2) / itemW).toInt().coerceIn(0, n - 1); if (rtl) n - 1 - vi else vi }

    Box(
        modifier
            .fillMaxWidth()
            .height(68.dp)
            .glass(CircleShape, GlassVariant.Regular, elevation = 18.dp)
            .onSizeChanged { widthPx = it.width }
            .pointerInput(n, rtl, widthPx) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> dragX = (o.x - itemW / 2).coerceIn(0f, widthPx - itemW) },
                    onDragEnd = {
                        val d = dragX ?: 0f
                        val vi = ((d + itemW / 2) / itemW).toInt().coerceIn(0, n - 1)
                        val idx = if (rtl) n - 1 - vi else vi
                        dragX = null
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSelect(idx)
                    },
                    onDragCancel = { dragX = null }
                ) { ch, dx -> ch.consume(); dragX = ((dragX ?: 0f) + dx).coerceIn(0f, widthPx - itemW) }
            }
            .padding(0.dp)
    ) {
        if (itemW > 0f) {
            val wDp = with(density) { itemW.toDp() }
            Box(
                Modifier
                    .align(AbsoluteAlignment.TopLeft)
                    .absoluteOffset { IntOffset(x.roundToInt(), 0) }
                    .width(wDp).fillMaxHeight()
                    .padding(6.dp)
                    .scale(stretch, 1f)
                    .glass(CircleShape, GlassVariant.Tinted, tint = C.Gold, elevation = 2.dp)
            )
        }
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { i, it ->
                val active = (hover ?: selected) == i
                val col by animateColorAsState(if (active) Color.White else C.Muted, label = "c")
                val sc by animateFloatAsState(if (active) 1.08f else 1f, spring<Float>(.5f), label = "sc")
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .clickable(remember { MutableInteractionSource() }, null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(i)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(it.icon, null, tint = col, modifier = Modifier.size(22.dp).scale(sc))
                    Spacer(Modifier.height(2.dp))
                    Text(it.label, color = col, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

/** تحكم مقسّم زجاجي (Segmented) بفقاعة بتتنقل */
@Composable
fun GlassSegmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var w by remember { mutableIntStateOf(0) }
    val n = options.size
    val iw = if (w == 0) 0f else w.toFloat() / n
    val x by animateFloatAsState(if (rtl) (n - 1 - selected) * iw else selected * iw, spring<Float>(.65f, 400f), label = "seg")
    val density = LocalDensity.current
    Box(modifier.height(44.dp).glass(CircleShape, GlassVariant.Clear, elevation = 4.dp).onSizeChanged { w = it.width }) {
        if (iw > 0) Box(
            Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset { IntOffset(x.roundToInt(), 0) }.width(with(density) { iw.toDp() }).fillMaxHeight()
                .padding(4.dp).glass(CircleShape, GlassVariant.Tinted, elevation = 0.dp)
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, s ->
                Box(Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null) { onSelect(i) },
                    contentAlignment = Alignment.Center) {
                    Text(s, color = if (i == selected) Color.White else C.Muted, fontSize = 13.sp,
                        fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(6.dp, 18.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(C.GoldSoft, C.Gold))))
        Spacer(Modifier.width(10.dp))
        Text(text, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}
