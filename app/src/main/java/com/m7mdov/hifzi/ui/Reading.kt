package com.m7mdov.hifzi.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.m7mdov.hifzi.data.*
import kotlinx.coroutines.launch

// ============================ المصحف ============================
@Composable
fun ReaderContent(pager: PagerState, d: UserData, fontSize: Int, top: Dp, onZoom: (Float) -> Unit, onZoomEnd: () -> Unit, onAyahTap: (AyahRef) -> Unit) {
    val paper = Papers[d.settings.paper.coerceIn(0, 2)]
    HorizontalPager(pager, Modifier.fillMaxSize().pinchZoom(onZoom, onZoomEnd), beyondViewportPageCount = 1, key = { it }) { i ->
        MushafPage(i + 1, paper, d.favKeys, fontSize, PageMode(),
            Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, top = top, bottom = 160.dp), onAyahTap)
    }
}

@Composable
fun ReaderChrome(pager: PagerState, d: UserData, zoomSize: Int?, onIndex: () -> Unit, onGoTo: () -> Unit, onPaper: (Int) -> Unit, onBookmark: (Int) -> Unit) {
    val p = LocalPalette.current
    val page = pager.currentPage + 1
    var paperOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.End) {
            GlassSurface(Modifier.fillMaxWidth().heightIn(min = 60.dp), shape = RoundedCornerShape(30.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onIndex) { Icon(Icons.Filled.Menu, "الفهرس", tint = p.text) }
                    Column(Modifier.weight(1f).clickable(onClick = onGoTo).padding(vertical = 6.dp)) {
                        Text("سورة ${Quran.surah(Quran.firstSurahOnPage(page)).name}", style = T.headline, color = p.text)
                        Text("صفحة ${page.ar()}، جزء ${Quran.juzOfPage(page).ar()}", style = T.caption, color = p.text2)
                    }
                    IconButton({ paperOpen = !paperOpen }) { Icon(Icons.Filled.Settings, "لون الخلفية", tint = p.text) }
                    IconButton({ onBookmark(page) }) {
                        Icon(if (d.bookmark == page) Icons.Filled.Star else Icons.Filled.Star, "الفاصل", tint = if (d.bookmark == page) p.title else p.text3)
                    }
                }
            }
            AnimatedVisibility(paperOpen, enter = fadeIn(), exit = fadeOut()) {
                PaperPicker(d.settings.paper, Modifier.padding(top = 8.dp, end = 40.dp)) { onPaper(it); paperOpen = false }
            }
        }
        if (zoomSize != null) GlassSurface(Modifier.align(Alignment.TopCenter).padding(top = 140.dp), shape = RoundedCornerShape(22.dp)) {
            Text("Tт  ${zoomSize.ar()}", style = T.title3, color = p.text, modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp))
        }
        // شريط التنقل بين الصفحات
        var drag by remember { mutableStateOf<Float?>(null) }
        GlassSurface(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 86.dp).fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(26.dp)) {
            Slider(drag ?: page.toFloat(), { drag = it }, valueRange = 1f..Quran.PAGES.toFloat(), modifier = Modifier.padding(horizontal = 16.dp),
                onValueChangeFinished = { drag?.let { v -> scope.launch { pager.scrollToPage(v.toInt() - 1) } }; drag = null },
                colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.surface2))
        }
        drag?.let { v ->
            GlassSurface(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 148.dp), shape = RoundedCornerShape(18.dp)) {
                val pg = v.toInt()
                Text("صفحة ${pg.ar()} · ${Quran.surah(Quran.firstSurahOnPage(pg)).name}", style = T.headline, color = p.text, modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
            }
        }
    }
}

// ============================ ورد النهاردة ============================
@Composable
fun WirdContent(pager: PagerState, pages: List<Int>, d: UserData, fontSize: Int, hide: Boolean, top: Dp, onZoom: (Float) -> Unit, onZoomEnd: () -> Unit, onAyahTap: (AyahRef) -> Unit) {
    val p = LocalPalette.current
    if (pages.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text("ما شاء الله — ختمت الخطة كلها. ربنا يثبّته في قلبك.", style = T.title3, color = p.title, textAlign = TextAlign.Center)
        }
        return
    }
    val paper = Papers[d.settings.paper.coerceIn(0, 2)]
    val mode = remember(d.wird, hide) { PageMode(d.wird.toSet(), hide) }
    HorizontalPager(pager, Modifier.fillMaxSize().pinchZoom(onZoom, onZoomEnd), beyondViewportPageCount = 1, key = { pages.getOrElse(it) { it } }) { i ->
        MushafPage(pages.getOrElse(i) { pages.last() }, paper, d.favKeys, fontSize, mode,
            Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, top = top, bottom = 100.dp), onAyahTap)
    }
}

@Composable
fun WirdChrome(pages: List<Int>, current: Int, d: UserData, hide: Boolean, onBack: () -> Unit, onToggleHide: () -> Unit, onMarkPage: (List<AyahRef>) -> Unit, onAdvance: () -> Unit) {
    val p = LocalPalette.current
    val page = pages.getOrNull(current)
    val targets = remember(d.wird, page) { if (page == null) emptyList() else d.wird.filter { Quran.pageOf(it) == page } }
    val pageDone = targets.isNotEmpty() && targets.all { d.isMemorized(it) }
    Box(Modifier.fillMaxSize()) {
        GlassSurface(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth().heightIn(min = 60.dp), shape = RoundedCornerShape(30.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onBack) { Icon(Icons.Filled.ArrowForward, "رجوع", tint = p.text) }
                Column(Modifier.weight(1f)) {
                    Text(if (page == null) "ورد النهاردة" else "ورد النهاردة · صفحة ${(current + 1).ar()} من ${pages.size.ar()}", style = T.headline, color = p.text)
                    Text("${quotaLabel(d.settings.quotaQ)} · حفظت ${d.wirdDone().ar()} من ${d.wird.size.ar()} آية", style = T.caption, color = p.text2)
                }
            }
        }
        if (page != null) Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassIconButton(if (hide) Icons.Filled.Lock else Icons.Filled.Face, if (hide) "إظهار الآيات" else "اختبر نفسك", size = 54.dp, onClick = onToggleHide)
            GlassSurface(Modifier.clickable(onClick = onAdvance).heightIn(min = 54.dp), shape = RoundedCornerShape(27.dp)) {
                Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Add, null, tint = p.text, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(6.dp))
                    Text("أسبق", style = T.headline, color = p.text)
                }
            }
            PillButton(if (pageDone) "الصفحة محفوظة" else "حفظت الصفحة دي", Modifier.weight(1f, fill = false), Icons.Filled.CheckCircle, filled = !pageDone) {
                if (!pageDone) onMarkPage(targets)
            }
        }
    }
}
