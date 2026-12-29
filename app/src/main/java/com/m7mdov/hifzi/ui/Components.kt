package com.m7mdov.hifzi.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.m7mdov.hifzi.data.ar
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.roundToInt

val LocalHaze = staticCompositionLocalOf<HazeState?> { null }
@Immutable data class GlassConfig(val blur: Boolean = true, val opaque: Boolean = false, val motion: Boolean = true)
val LocalGlass = staticCompositionLocalOf { GlassConfig() }

/** زجاج للطبقة العائمة بس (الأشرطة والأزرار العائمة) — المحتوى نفسه معتم */
@Composable
fun GlassSurface(modifier: Modifier = Modifier, shape: Shape = CircleShape, contentAlignment: Alignment = Alignment.Center, content: @Composable BoxScope.() -> Unit) {
    val p = LocalPalette.current; val cfg = LocalGlass.current; val haze = LocalHaze.current
    val fill = if (cfg.opaque || haze == null || !cfg.blur) Modifier.background(p.glassSolid)
               else Modifier.hazeEffect(haze, HazeStyle(backgroundColor = p.bg, tint = HazeTint(p.glassTint), blurRadius = 22.dp))
    Box(
        modifier.shadow(8.dp, shape, clip = false, ambientColor = Color(0x22000000), spotColor = Color(0x33000000))
            .clip(shape).then(fill).glassRim(shape, p.isDark),
        contentAlignment = contentAlignment, content = content
    )
}

private fun Modifier.glassRim(shape: Shape, dark: Boolean) = drawWithCache {
    val o = shape.createOutline(size, layoutDirection, this)
    val hi = if (dark) .35f else .85f
    val rim = Brush.linearGradient(0f to Color.White.copy(alpha = hi), .4f to Color.White.copy(alpha = .05f), 1f to Color.White.copy(alpha = hi * .5f),
        start = Offset.Zero, end = Offset(size.width, size.height))
    val sheen = Brush.verticalGradient(0f to Color.White.copy(alpha = if (dark) .08f else .28f), .5f to Color.Transparent)
    val sw = 1.dp.toPx()
    onDrawWithContent { drawOutline(o, sheen); drawContent(); drawOutline(o, rim, style = Stroke(sw)) }
}

@Composable
private fun pressScale(src: MutableInteractionSource): State<Float> {
    val pressed by src.collectIsPressedAsState()
    val motion = LocalGlass.current.motion
    return animateFloatAsState(if (pressed && motion) .95f else 1f, spring(dampingRatio = .55f, stiffness = 700f), label = "press")
}

@Composable
fun GlassIconButton(icon: ImageVector, description: String, modifier: Modifier = Modifier, size: Dp = 46.dp, onClick: () -> Unit) {
    val p = LocalPalette.current; val src = remember { MutableInteractionSource() }; val sc = pressScale(src)
    GlassSurface(modifier.size(size).graphicsLayer { scaleX = sc.value; scaleY = sc.value }
        .semantics { contentDescription = description }.clickable(src, null, role = Role.Button, onClick = onClick)) {
        Icon(icon, null, tint = p.text, modifier = Modifier.size(size * .46f))
    }
}

/** الزرار البني الممتلي (زي «التالي») — الأكشن الأساسي */
@Composable
fun PillButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, filled: Boolean = true, enabled: Boolean = true, onClick: () -> Unit) {
    val p = LocalPalette.current; val src = remember { MutableInteractionSource() }; val sc = pressScale(src)
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier.graphicsLayer { scaleX = sc.value; scaleY = sc.value; alpha = if (enabled) 1f else .45f }
            .heightIn(min = 54.dp).clip(shape)
            .then(if (filled) Modifier.background(p.button) else Modifier.border(1.5.dp, p.stroke, shape))
            .clickable(src, null, enabled = enabled, role = Role.Button) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() }
            .padding(horizontal = 26.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        val c = if (filled) p.onButton else p.text2
        Text(text, style = T.headline, color = c)
        if (icon != null) { Spacer(Modifier.width(10.dp)); Icon(icon, null, tint = c, modifier = Modifier.size(20.dp)) }
    }
}

/** شارة «جديد» */
@Composable
fun NewBadge(text: String = "جديد") {
    val p = LocalPalette.current
    Text(text, style = T.caption, color = p.onButton,
        modifier = Modifier.background(p.button, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 1.dp))
}

/** سطر مميزات: دايرة صح + شارة جديد + كلام بولد */
@Composable
fun FeatureLine(text: String, isNew: Boolean = true) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(p.surface2), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Check, null, tint = p.text2, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Row(Modifier.weight(1f)) {
            if (isNew) { Box(Modifier.padding(top = 4.dp)) { NewBadge() }; Spacer(Modifier.width(6.dp)) }
            Text(text, style = T.bodyBold, color = p.text)
        }
    }
}

/** أيقونة جوه دواير متداخلة (زي رسمة صفحة التعريف) */
@Composable
fun IconHalo(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 200.dp) {
    val p = LocalPalette.current
    Box(modifier.size(size).drawBehind {
        drawCircle(p.surface2.copy(alpha = .55f)); drawCircle(p.surface2, radius = this.size.minDimension * .36f)
    }, contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = p.button, modifier = Modifier.size(size * .38f))
    }
}

/** كارت محتوى معتم بحدود ناعمة (زي كروت «القارئ/التفسير») */
@Composable
fun SandCard(modifier: Modifier = Modifier, padding: Dp = 16.dp, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current; val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.clip(shape).background(p.surface).border(1.dp, p.stroke, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(padding),
        content = content
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Text(text, style = T.subhead.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = p.text3, modifier = modifier.padding(start = 6.dp, top = 18.dp, bottom = 6.dp))
}

/** صف قايمة (زي صفحة «المزيد»): أيقونة + عنوان + شارة رقم اختيارية */
@Composable
fun ListRow(icon: ImageVector, title: String, sub: String? = null, count: Int? = null, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = p.accent, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = T.body, color = p.text)
            if (sub != null) Text(sub, style = T.footnote, color = p.text3)
        }
        if (count != null) Text(count.ar(), style = T.headline, color = Color.White,
            modifier = Modifier.background(p.accent, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 4.dp))
    }
}

@Composable
fun ListGroup(content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current; val shape = RoundedCornerShape(22.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(p.surface).border(1.dp, p.stroke, shape), content = content)
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, action: String? = null, onAction: () -> Unit = {}) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(110.dp).clip(CircleShape).background(p.surface2), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = p.button, modifier = Modifier.size(50.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = T.title2, color = p.title, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, style = T.callout.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = p.text2, textAlign = TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(28.dp)); PillButton(action, Modifier.fillMaxWidth(), onClick = onAction) }
    }
}

/** حلقة تقدّم صغيرة بالنسبة (زي اللي في ركن صفحة التعريف) */
@Composable
fun RingBadge(f: Float, modifier: Modifier = Modifier, size: Dp = 84.dp) {
    val p = LocalPalette.current
    Box(modifier.size(size).shadow(6.dp, CircleShape).background(p.surface, CircleShape).drawBehind {
        val sw = 5.dp.toPx(); val inset = sw * 1.6f
        val tl = Offset(inset, inset); val s = androidx.compose.ui.geometry.Size(this.size.width - inset * 2, this.size.height - inset * 2)
        drawArc(p.surface2, 0f, 360f, false, tl, s, style = Stroke(sw))
        drawArc(p.button, -90f, 360f * f.coerceIn(0f, 1f), false, tl, s, style = Stroke(sw, cap = StrokeCap.Round))
    }, contentAlignment = Alignment.Center) {
        Text("٪${(f * 100).roundToInt().ar()}", style = T.subhead.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = p.text2)
    }
}

/** تحكم مقسّم (محتوى) */
@Composable
fun Segmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current; val motion = LocalGlass.current.motion
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var w by remember { mutableIntStateOf(0) }; val n = options.size
    val iw = if (w == 0) 0f else w.toFloat() / n
    val x = animateFloatAsState(if (rtl) (n - 1 - selected) * iw else selected * iw, if (motion) spring<Float>(dampingRatio = .8f, stiffness = 500f) else snap<Float>(), label = "seg")
    val density = LocalDensity.current
    Box(modifier.height(42.dp).clip(RoundedCornerShape(14.dp)).background(p.surface2).onSizeChanged { w = it.width }) {
        if (iw > 0) Box(Modifier.align(AbsoluteAlignment.CenterLeft).absoluteOffset { IntOffset(x.value.roundToInt(), 0) }
            .width(with(density) { iw.toDp() }).fillMaxHeight().padding(3.dp).shadow(2.dp, RoundedCornerShape(11.dp)).background(p.surface, RoundedCornerShape(11.dp)))
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, s ->
                Box(Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { onSelect(i) }, contentAlignment = Alignment.Center) {
                    Text(s, style = T.footnote, color = if (i == selected) p.text else p.text2, maxLines = 1)
                }
            }
        }
    }
}

@Immutable data class TabItem(val label: String, val icon: ImageVector)

/** شريط التبويب العائم الزجاجي — بيدعم السحب، والمختار بس هو اللي بيتلوّن */
@Composable
fun GlassTabBar(items: List<TabItem>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current; val motion = LocalGlass.current.motion
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current; val haptic = LocalHapticFeedback.current
    var widthPx by remember { mutableIntStateOf(0) }; val n = items.size
    val itemW = if (widthPx == 0) 0f else widthPx.toFloat() / n
    var dragX by remember { mutableStateOf<Float?>(null) }
    val sel = selected.coerceIn(-1, n - 1)
    val target = dragX ?: (if (rtl) (n - 1 - sel.coerceAtLeast(0)) * itemW else sel.coerceAtLeast(0) * itemW)
    val x = animateFloatAsState(target, if (dragX != null || !motion) snap<Float>() else spring<Float>(dampingRatio = .72f, stiffness = 420f), label = "x")
    val hover = dragX?.let { d -> if (itemW <= 0f) null else ((d + itemW / 2) / itemW).toInt().coerceIn(0, n - 1).let { if (rtl) n - 1 - it else it } }
    GlassSurface(
        modifier.fillMaxWidth().height(64.dp).onSizeChanged { widthPx = it.width }
            .pointerInput(n, rtl, widthPx) {
                val iw = if (widthPx == 0) 1f else widthPx.toFloat() / n; val maxX = (widthPx - iw).coerceAtLeast(0f)
                detectHorizontalDragGestures(
                    onDragStart = { o -> dragX = (o.x - iw / 2).coerceIn(0f, maxX) },
                    onDragEnd = { val vi = (((dragX ?: 0f) + iw / 2) / iw).toInt().coerceIn(0, n - 1); dragX = null
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress); onSelect(if (rtl) n - 1 - vi else vi) },
                    onDragCancel = { dragX = null }
                ) { ch, dx -> ch.consume(); dragX = ((dragX ?: 0f) + dx).coerceIn(0f, maxX) }
            },
        shape = RoundedCornerShape(32.dp), contentAlignment = Alignment.TopStart
    ) {
        if (itemW > 0f && (sel >= 0 || dragX != null)) Box(Modifier.align(AbsoluteAlignment.CenterLeft).absoluteOffset { IntOffset(x.value.roundToInt(), 0) }
            .width(with(density) { itemW.toDp() }).fillMaxHeight().padding(5.dp).clip(RoundedCornerShape(27.dp)).background(p.button.copy(alpha = if (p.isDark) .2f else .12f)))
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { i, it ->
                val active = (hover ?: sel) == i; val c = if (active) p.text else p.text3
                Column(Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = it.label }
                    .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(it.icon, null, tint = c, modifier = Modifier.size(24.dp))
                    Text(it.label, style = T.caption, color = c, maxLines = 1)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = p.bg, contentColor = p.text,
        scrimColor = Color.Black.copy(alpha = .35f), shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), content = content)
    }
}

/** زرار صغير داخل المحتوى/الشيت */
@Composable
fun SmallAction(icon: ImageVector?, text: String, modifier: Modifier = Modifier, primary: Boolean = false, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp)).background(if (primary) p.button else p.surface2)
        .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (icon != null) { Icon(icon, null, tint = if (primary) p.onButton else p.text, modifier = Modifier.size(19.dp)); if (text.isNotEmpty()) Spacer(Modifier.width(6.dp)) }
        if (text.isNotEmpty()) Text(text, style = T.subhead, color = if (primary) p.onButton else p.text)
    }
}
