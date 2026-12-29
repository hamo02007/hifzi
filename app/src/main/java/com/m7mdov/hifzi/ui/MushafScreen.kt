package com.m7mdov.hifzi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.AppState
import com.m7mdov.hifzi.data.AppStore
import com.m7mdov.hifzi.data.Ayah
import com.m7mdov.hifzi.data.QuranData
import com.m7mdov.hifzi.data.Surah
import com.m7mdov.hifzi.data.ar
import com.m7mdov.hifzi.ui.theme.Fonts
import com.m7mdov.hifzi.ui.theme.Hx
import com.m7mdov.hifzi.ui.theme.LocalPalette
import com.m7mdov.hifzi.ui.theme.ReadingMode
import com.m7mdov.hifzi.ui.theme.ReadingModes
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Immutable
private class PageBlock(val header: Surah?, val ayat: List<Ayah>)

private fun buildBlocks(ayat: List<Ayah>, q: QuranData): List<PageBlock> {
    val out = ArrayList<PageBlock>()
    var cur = ArrayList<Ayah>()
    var header: Surah? = null
    var started = false
    for (a in ayat) {
        if (a.number == 1) {
            if (started) out.add(PageBlock(header, cur))
            cur = ArrayList()
            header = q.surah(a.surah)
        }
        started = true
        cur.add(a)
    }
    if (started) out.add(PageBlock(header, cur))
    return out
}

@Composable
fun MushafScreen(
    quran: QuranData,
    state: AppState,
    store: AppStore,
    jumpTo: Int?,
    onJumpConsumed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val mode = ReadingModes[state.readingMode.coerceIn(0, ReadingModes.lastIndex)]
    val pager = rememberPagerState(initialPage = (store.lastReadPage - 1).coerceIn(0, quran.pageCount - 1)) { quran.pageCount }
    val scope = rememberCoroutineScope()

    LaunchedEffect(jumpTo) {
        if (jumpTo != null) {
            pager.scrollToPage((jumpTo - 1).coerceIn(0, quran.pageCount - 1))
            onJumpConsumed()
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.distinctUntilChanged().collect { store.lastReadPage = it + 1 }
    }

    var sheetAyah by remember { mutableStateOf<Ayah?>(null) }
    var sheetOpen by remember { mutableStateOf(false) }
    var indexOpen by remember { mutableStateOf(false) }
    val highlight = if (sheetOpen) sheetAyah?.key else null
    val todayRange = if (state.finished) IntRange.EMPTY else state.todayFrom..state.todayTo

    Box(modifier.fillMaxSize()) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            key = { it },
        ) { index ->
            val page = index + 1
            MushafPage(
                page = page,
                quran = quran,
                mode = mode,
                fontScale = state.fontScale,
                highlighted = highlight,
                isToday = page in todayRange,
                onLongPress = { a -> sheetAyah = a; sheetOpen = true },
            )
        }

        // شريط القارئ العلوي (Glass)
        val current by remember { derivedStateOf { pager.currentPage + 1 } }
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .fillMaxWidth()
                .height(56.dp)
                .liquidGlass(CircleShape)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconCircle(HIcons.List, "فهرس السور") { indexOpen = true }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(quran.firstSurahOnPage(current).name, fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1)
                Text("الجزء ${quran.juzOfPage(current).ar()} • صفحة ${current.ar()}", color = Hx.T2, fontSize = 12.sp)
            }
            Box(
                Modifier.heightIn(min = 44.dp).pressable { scope.launch { pager.animateScrollToPage(state.nextPage - 1) } }
                    .clip(CircleShape).background(p.accentSoft).padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Text("الورد", color = p.accent2, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        }

        // فهرس السور
        GlassSheet(indexOpen, { indexOpen = false }, title = "فهرس السور", tall = true) {
            LazyColumn(Modifier.weight(1f)) {
                items(quran.surahs, key = { it.number }, contentType = { 0 }) { s ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .pressable {
                                scope.launch { pager.scrollToPage(s.startPage - 1) }
                                indexOpen = false
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StarNumber(s.number.ar())
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.name, fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Text("${if (s.meccan) "مكية" else "مدنية"} • ${s.ayahCount.ar()} آية", color = Hx.T2, fontSize = 13.sp)
                        }
                        Text("ص ${s.startPage.ar()}", color = Hx.T2, fontSize = 13.sp)
                    }
                }
            }
        }

        // لوح الآية: التفسير والحفظ في «آيات أثّرت فيّ»
        GlassSheet(sheetOpen, { sheetOpen = false }, title = "الآية") {
            sheetAyah?.let { a -> AyahDetails(quran, a, state, store, onDone = { sheetOpen = false }) }
        }
    }
}

@Composable
private fun MushafPage(
    page: Int,
    quran: QuranData,
    mode: ReadingMode,
    fontScale: Float,
    highlighted: Long?,
    isToday: Boolean,
    onLongPress: (Ayah) -> Unit,
) {
    val p = LocalPalette.current
    val ayat = remember(page) { quran.ayatOfPage(page) }
    val blocks = remember(ayat) { buildBlocks(ayat, quran) }
    val fontSize = (24f * fontScale).sp
    val marker = remember(mode, p) { lerp(p.accentDeep, mode.ink, 0.25f) }
    val hl = remember(p) { p.accent.copy(alpha = 0.22f) }
    val shape = RoundedCornerShape(10.dp)

    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(start = 10.dp, end = 10.dp, top = 76.dp, bottom = 8.dp)
            .navigationBarsPadding()
            .padding(bottom = 86.dp),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .shadow(14.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape)
                .background(mode.paper)
                .padding(4.dp)
                .border(1.dp, mode.frame, RoundedCornerShape(8.dp))
                .padding(3.dp)
                .border(0.6.dp, mode.frame, RoundedCornerShape(6.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("الجزء ${quran.juzOfPage(page).ar()}", color = mode.ink.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.weight(1f))
                if (isToday) {
                    Box(Modifier.clip(CircleShape).background(p.accent.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 3.dp)) {
                        Text("ورد اليوم", color = lerp(p.accentDeep, mode.ink, 0.2f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            blocks.forEach { b ->
                if (b.header != null) {
                    SurahHeader(b.header, mode)
                    if (b.header.number != 1 && b.header.number != 9) {
                        Text(
                            quran.basmala, Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            fontFamily = Fonts.Quran, fontSize = (22f * fontScale).sp, color = mode.ink, textAlign = TextAlign.Center,
                        )
                    }
                }
                if (b.ayat.isNotEmpty()) {
                    AyahText(
                        ayat = b.ayat,
                        textColor = mode.ink,
                        markerColor = marker,
                        fontSize = fontSize,
                        highlightedKey = highlighted,
                        highlightColor = hl,
                        modifier = Modifier.fillMaxWidth(),
                        onAyahLongPress = onLongPress,
                        onAyahTap = onLongPress,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(page.ar(), Modifier.fillMaxWidth(), color = mode.ink.copy(alpha = 0.6f), fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SurahHeader(s: Surah, mode: ReadingMode) {
    val p = LocalPalette.current
    val shape = CircleShape
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .height(46.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color.Transparent, p.accent.copy(alpha = 0.16f), Color.Transparent)))
            .border(1.dp, mode.frame, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text("سورة ${s.name}", fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = mode.ink)
    }
}
