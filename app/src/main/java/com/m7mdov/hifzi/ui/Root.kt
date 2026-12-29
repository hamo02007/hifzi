package com.m7mdov.hifzi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m7mdov.hifzi.BuildConfig
import com.m7mdov.hifzi.data.AppState
import com.m7mdov.hifzi.data.AppStore
import com.m7mdov.hifzi.data.QuranData
import com.m7mdov.hifzi.data.QuranRepository
import com.m7mdov.hifzi.ui.theme.Fonts
import com.m7mdov.hifzi.ui.theme.HifziTheme
import com.m7mdov.hifzi.ui.theme.Hx
import com.m7mdov.hifzi.ui.theme.IslamicPalettes
import com.m7mdov.hifzi.ui.theme.LocalPalette

@Composable
fun HifziRoot(store: AppStore) {
    val state by store.state.collectAsStateWithLifecycle()
    val palette = remember(state.paletteId) { IslamicPalettes.byId(state.paletteId) }
    val ctx = LocalContext.current
    HifziTheme(palette) {
        AppBackground {
            val quran by produceState<Result<QuranData>?>(null) {
                value = runCatching { QuranRepository.load(ctx) }
            }
            when (val r = quran) {
                null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 2.dp)
                }
                else -> {
                    val data = r.getOrNull()
                    if (data != null) MainScaffold(data, state, store) else MissingData()
                }
            }
        }
    }
}

@Composable
private fun MissingData() {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        FrostCard {
            Text("بيانات المصحف مش موجودة", fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Spacer(Modifier.height(6.dp))
            Text("النسخة دي اتبنت من غير ملفات المصحف. نزّل النسخة من صفحة الإصدارات.", color = Hx.T2, fontSize = 15.sp)
        }
    }
}

private class TabItem(val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabItem("الورد", HIcons.Sunrise),
    TabItem("المصحف", HIcons.Book),
    TabItem("آياتي", HIcons.Bookmark),
    TabItem("المزيد", HIcons.More),
)

@Composable
private fun MainScaffold(quran: QuranData, state: AppState, store: AppStore) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var jump by remember { mutableStateOf<Int?>(null) }
    var collapsed by remember { mutableStateOf(false) }
    val sheets = remember { mutableIntStateOf(0) }
    var whatsNew by remember { mutableStateOf(state.seenVersion != BuildConfig.VERSION_NAME) }
    val reduceMotion = rememberReduceMotion()

    val nested = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -12f) collapsed = true else if (available.y > 12f) collapsed = false
                return Offset.Zero
            }
        }
    }
    val openPage: (Int) -> Unit = remember { { page: Int -> jump = page; tab = 1 } }

    BackHandler(enabled = tab != 0) { tab = 0 }

    CompositionLocalProvider(LocalSheetCount provides sheets) {
        Box(Modifier.fillMaxSize().nestedScroll(nested)) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    if (reduceMotion) fadeIn(tween(120)) togetherWith fadeOut(tween(90))
                    else (fadeIn(tween(260)) + scaleIn(Motion.smooth(), initialScale = 0.985f)) togetherWith fadeOut(tween(140))
                },
                label = "tabs",
            ) { t ->
                when (t) {
                    0 -> HomeScreen(quran, state, store, openPage)
                    1 -> MushafScreen(quran, state, store, jump, { jump = null })
                    2 -> AyatScreen(quran, state, store, openPage)
                    else -> SettingsScreen(quran, state, store, onWhatsNew = { whatsNew = true })
                }
            }

            AnimatedVisibility(
                visible = sheets.intValue == 0,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(Motion.bouncy()) { it } + fadeIn(),
                exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(180)),
            ) {
                GlassTabBar(tab, collapsed) { i -> tab = i; collapsed = false }
            }

            GlassSheet(whatsNew, { whatsNew = false; store.markSeen(BuildConfig.VERSION_NAME) }) {
                WhatsNewContent { whatsNew = false; store.markSeen(BuildConfig.VERSION_NAME) }
            }
        }
    }
}

/** شريط التبويب العائم: كبسولة Glass + عدسة Identity تنزلق تحت التبويب النشط. يصغر مع التمرير. */
@Composable
private fun GlassTabBar(selected: Int, collapsed: Boolean, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    val density = LocalDensity.current
    var widthPx by remember { mutableIntStateOf(0) }
    val lens = animateFloatAsState(selected.toFloat(), Motion.bouncy(), label = "lens")
    val shrink = animateFloatAsState(if (collapsed) 1f else 0f, Motion.bouncy(), label = "shrink")
    val height = 66.dp

    Box(
        Modifier
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .fillMaxWidth()
            .graphicsLayer {
                val s = 1f - 0.12f * shrink.value
                scaleX = s; scaleY = s
                translationY = 8.dp.toPx() * shrink.value
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
            }
            .height(height)
            .liquidGlass(CircleShape)
            .onSizeChanged { widthPx = it.width }
            .padding(5.dp),
    ) {
        val n = tabs.size
        // العدسة (Identity): الموضع يُقرأ في مرحلة الرسم فقط
        if (widthPx > 0) {
            val inner = widthPx - with(density) { 10.dp.toPx() }
            val itemW = inner / n
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(with(density) { itemW.toDp() })
                    .graphicsLayer { translationX = -itemW * lens.value }
                    .align(Alignment.CenterStart)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f)),
            )
        }
        Row(Modifier.fillMaxSize()) {
            tabs.forEachIndexed { i, t ->
                val sel = i == selected
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pressable(role = Role.Tab, haptic = true) { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        t.icon, t.label,
                        Modifier.size(24.dp).graphicsLayer { val s = if (sel) 1.06f else 1f; scaleX = s; scaleY = s },
                        tint = if (sel) p.accent2 else Hx.T2,
                    )
                    Text(
                        t.label,
                        Modifier.graphicsLayer { alpha = 1f - shrink.value },
                        color = if (sel) p.accent2 else Hx.T2,
                        fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1,
                    )
                }
            }
        }
    }
}
