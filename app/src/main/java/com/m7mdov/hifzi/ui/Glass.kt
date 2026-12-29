package com.m7mdov.hifzi.ui

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.ui.theme.Fonts
import com.m7mdov.hifzi.ui.theme.Hx
import com.m7mdov.hifzi.ui.theme.LocalPalette

/* ───────────── الحركة ───────────── */

object Motion {
    fun <T> smooth() = spring<T>(dampingRatio = 1f, stiffness = 200f)
    fun <T> bouncy() = spring<T>(dampingRatio = 0.7f, stiffness = 300f)
    fun <T> snappy() = spring<T>(dampingRatio = 0.85f, stiffness = 600f)
}

/** تقليل الحركة: لو مقياس الحركة في النظام = 0. */
@Composable
fun rememberReduceMotion(): Boolean {
    val ctx = LocalContext.current
    return remember {
        runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
            .getOrDefault(false)
    }
}

/* ───────────── الخلفية: تدرّج + كرات ضوء ثابتة + Scrim ───────────── */

@Composable
fun AppBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val p = LocalPalette.current
    Box(
        modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val r = (maxOf(w, h) * 0.55f).coerceAtLeast(1f)
                val orb1 = Brush.radialGradient(listOf(p.orb1.copy(alpha = 0.30f), Color.Transparent), Offset(w * 0.92f, h * 0.06f), r)
                val orb2 = Brush.radialGradient(listOf(p.orb2.copy(alpha = 0.40f), Color.Transparent), Offset(w * 0.02f, h * 0.55f), r)
                val orb3 = Brush.radialGradient(listOf(p.orb3.copy(alpha = 0.42f), Color.Transparent), Offset(w * 0.85f, h * 0.98f), r)
                val scrim = Brush.verticalGradient(
                    0f to p.bg.copy(alpha = 0.25f), 0.5f to p.bg.copy(alpha = 0.55f), 1f to p.bg.copy(alpha = 0.80f),
                )
                onDrawBehind {
                    drawRect(p.bg)
                    drawRect(orb1); drawRect(orb2); drawRect(orb3)
                    drawRect(scrim)
                }
            },
        content = content,
    )
}

/* ───────────── المواد ───────────── */

private fun rimBrush(strength: Float) = Brush.linearGradient(
    0f to Color.White.copy(alpha = 0.42f * strength),
    0.38f to Color.White.copy(alpha = 0.04f * strength),
    0.62f to Color.White.copy(alpha = 0.04f * strength),
    1f to Color.White.copy(alpha = 0.16f * strength),
)

/** Liquid Glass للطبقات العائمة فقط: لون نصف شفاف + لمعة علوية + حافة ضوئية. بدون تمويه حي (أخف على أضعف معالج). */
fun Modifier.liquidGlass(shape: Shape, fill: Color = Hx.Glass, elevation: Dp = 14.dp): Modifier = this
    .shadow(elevation, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.65f), spotColor = Color.Black.copy(alpha = 0.65f))
    .clip(shape)
    .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val h = size.height.coerceAtLeast(1f)
        val tint = Brush.verticalGradient(listOf(fill, fill.copy(alpha = (fill.alpha + 0.12f).coerceAtMost(1f))), endY = h)
        val sheen = Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.10f), 0.45f to Color.White.copy(alpha = 0.02f), 1f to Color.Transparent, endY = h,
        )
        val rim = rimBrush(1f)
        val stroke = Stroke(width = 1.dp.toPx() * 2f)
        onDrawBehind {
            drawOutline(outline, tint)
            drawOutline(outline, sheen)
            drawOutline(outline, rim, style = stroke)
        }
    }

/** Frost لبطاقات المحتوى: معتم نسبيًا + لمعة قطرية + حافة ضوئية + ظل حقيقي. */
fun Modifier.frost(shape: Shape = RoundedCornerShape(24.dp), elevation: Dp = 10.dp): Modifier = this
    .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.7f), spotColor = Color.Black.copy(alpha = 0.7f)) else Modifier)
    .clip(shape)
    .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val sheen = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.05f), Color.Transparent), Offset.Zero, Offset(size.width, size.height))
        val stroke = Stroke(width = 1.dp.toPx() * 2f)
        val rim = rimBrush(0.9f)
        onDrawBehind {
            drawOutline(outline, Hx.Frost)
            drawOutline(outline, sheen)
            drawOutline(outline, rim, style = stroke)
        }
    }

/* ───────────── التفاعل ───────────── */

/** ضغطة: تصغير 0.96 + شفافية 0.85 (snappy) ثم ارتداد (bouncy). القيم تُقرأ في مرحلة الرسم فقط. */
@Composable
fun Modifier.pressable(
    enabled: Boolean = true,
    role: Role = Role.Button,
    haptic: Boolean = false,
    onClick: () -> Unit,
): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) 0.96f else 1f, if (pressed) Motion.snappy() else Motion.bouncy(), label = "press")
    val alpha = animateFloatAsState(if (pressed) 0.85f else 1f, Motion.snappy(), label = "pressA")
    val hf = LocalHapticFeedback.current
    return this
        .graphicsLayer { scaleX = scale.value; scaleY = scale.value; this.alpha = alpha.value }
        .clickable(src, null, enabled, role = role) {
            if (haptic) hf.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/* ───────────── مكونات ───────────── */

@Composable
fun FrostCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().frost().padding(18.dp), content = content)
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp), color = Hx.T2, fontSize = 13.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun LargeTitle(top: String, title: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 4.dp)) {
        Text(top, color = Hx.T2, fontSize = 15.sp)
        Text(title, fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 42.sp, color = Hx.Ivory)
    }
}

/** الزر الأساسي: تدرج ذهبي + نص داكن + لمعة علوية. واحد فقط في كل بطاقة. */
@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = CircleShape
    Row(
        modifier
            .heightIn(min = 50.dp)
            .pressable(enabled, haptic = true, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .shadow(if (enabled) 10.dp else 0.dp, shape, ambientColor = p.accent, spotColor = p.accent)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(p.accent2, p.accent)))
            .drawWithCache {
                val sheen = Brush.verticalGradient(0f to Color.White.copy(alpha = 0.35f), 0.5f to Color.Transparent)
                onDrawBehind { drawRect(sheen, size = size.copy(height = size.height / 2f)) }
            }
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp), tint = p.accentInk)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = p.accentInk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        modifier
            .heightIn(min = 50.dp)
            .pressable(enabled, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp), tint = Hx.Ivory)
            if (text.isNotEmpty()) Spacer(Modifier.width(6.dp))
        }
        if (text.isNotEmpty()) Text(text, color = Hx.Ivory, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun IconCircle(icon: ImageVector, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(44.dp).pressable(onClick = onClick).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, Modifier.size(20.dp), tint = Hx.Ivory) }
}

/** فلتر: عادي white 8%، ومحدد gold-soft مع إطار gold-line. */
@Composable
fun FilterPill(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = CircleShape
    Box(
        modifier
            .heightIn(min = 44.dp)
            .pressable(role = Role.RadioButton, haptic = true, onClick = onClick)
            .clip(shape)
            .background(if (selected) p.accentSoft else Color.White.copy(alpha = 0.08f))
            .then(if (selected) Modifier.border(1.dp, p.accentLine, shape) else Modifier)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (selected) p.accent2 else Hx.Ivory, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

/** رقم داخل النجمة الثمانية (التوقيع البصري). */
@Composable
fun StarNumber(number: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(modifier.size(38.dp), contentAlignment = Alignment.Center) {
        val s = RoundedCornerShape(4.dp)
        Box(Modifier.size(27.dp).border(1.4.dp, p.accentLine, s))
        Box(Modifier.size(27.dp).graphicsLayer { rotationZ = 45f }.border(1.4.dp, p.accentLine, s))
        Text(number, color = p.accent2, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun GlassField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    numeric: Boolean = false,
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(14.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        textStyle = TextStyle(color = Hx.Ivory, fontSize = 16.sp, fontFamily = Fonts.Ui, textDirection = TextDirection.Content),
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text),
        cursorBrush = SolidColor(p.accent),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, color = Hx.T3, fontSize = 16.sp)
                inner()
            }
        },
    )
}

/* ───────────── اللوح السفلي ───────────── */

/** عدد الألواح المفتوحة: شريط التبويب ينزل للخارج لما أي لوح يفتح. */
val LocalSheetCount = staticCompositionLocalOf { mutableIntStateOf(0) }

@Composable
fun GlassSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String? = null,
    tall: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val counter = LocalSheetCount.current
    val dismiss by rememberUpdatedState(onDismiss)
    if (visible) {
        DisposableEffect(Unit) {
            counter.intValue += 1
            onDispose { counter.intValue -= 1 }
        }
        BackHandler { dismiss() }
    }
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible, enter = fadeIn(tween(220)), exit = fadeOut(tween(200))) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                    .pointerInput(Unit) { detectTapGestures { dismiss() } },
            )
        }
        AnimatedVisibility(
            visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(Motion.smooth()) { it } + fadeIn(tween(160)),
            exit = slideOutVertically(tween(240)) { it } + fadeOut(tween(220)),
        ) {
            val shape = RoundedCornerShape(34.dp)
            val base = Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(6.dp)
            Column(
                (if (tall) base.fillMaxHeight(0.88f) else base.heightIn(max = 720.dp))
                    .liquidGlass(shape, Hx.SheetGlass, 18.dp)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .then(if (tall) Modifier else Modifier.verticalScroll(rememberScrollState()))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(38.dp, 5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f)))
                Spacer(Modifier.height(10.dp))
                if (title != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f), fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Hx.Ivory)
                        IconCircle(HIcons.Close, "إغلاق", Modifier.size(44.dp)) { dismiss() }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                content()
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
