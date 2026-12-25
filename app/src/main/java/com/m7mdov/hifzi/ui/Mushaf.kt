package com.m7mdov.hifzi.ui

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** عارض صفحات المصحف (PDF) — صفحة واحدة بتترسم في المرة + كاش صغير عشان الذاكرة */
class MushafRenderer(file: java.io.File) {
    private val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(pfd)
    val count = renderer.pageCount
    private val cache = object : LruCache<Int, Bitmap>(4) {}

    @Synchronized
    fun render(index: Int, width: Int): Bitmap {
        cache.get(index)?.let { if (it.width == width) return it }
        val page = renderer.openPage(index)
        val h = (width.toFloat() * page.height / page.width).toInt()
        val bmp = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.WHITE)
        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        page.close()
        cache.put(index, bmp)
        return bmp
    }

    @Synchronized
    fun close() { try { renderer.close(); pfd.close() } catch (_: Exception) {} }
}

@Composable
fun MushafScreen() {
    var mode by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        GlassSegmented(listOf("المصحف", "الآيات (تحديد وتفسير)"), mode, Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) { mode = it }
        Box(Modifier.weight(1f)) { if (mode == 0) PdfMushaf() else TextMushaf() }
    }
}

private val invert = ColorMatrix(floatArrayOf(
    -1f, 0f, 0f, 0f, 255f,
    0f, -1f, 0f, 0f, 255f,
    0f, 0f, -1f, 0f, 255f,
    0f, 0f, 0f, 1f, 0f))

@Composable
private fun PdfMushaf() {
    val ctx = LocalContext.current
    val renderer by produceState<MushafRenderer?>(null) {
        value = withContext(Dispatchers.IO) { try { MushafRenderer(Quran.mushafFile(ctx)) } catch (e: Exception) { null } }
    }
    DisposableEffect(renderer) { onDispose { renderer?.close() } }
    val r = renderer ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = C.Gold) }; return
    }
    val pager = rememberPagerState(initialPage = (Store.mushafPage - 1).coerceIn(0, r.count - 1)) { r.count }
    val scope = rememberCoroutineScope()
    var night by remember { mutableStateOf(false) }
    var index by remember { mutableStateOf(false) }
    var addFav by remember { mutableStateOf(false) }
    val widthPx = with(androidx.compose.ui.platform.LocalDensity.current) { (LocalConfiguration.current.screenWidthDp.dp.toPx()).toInt() }
        .coerceAtMost(1400)
    LaunchedEffect(pager.currentPage) { Store.mushafPage = pager.currentPage + 1 }

    Box(Modifier.fillMaxSize()) {
        // في الاتجاه العربي الصفحة اللي بعدها على الشمال زي المصحف الورقي
        HorizontalPager(pager, Modifier.fillMaxSize(), beyondBoundsPageCount = 1) { p ->
            val bmp by produceState<Bitmap?>(null, p, widthPx) { value = withContext(Dispatchers.IO) { r.render(p, widthPx) } }
            Box(Modifier.fillMaxSize().padding(horizontal = 10.dp).padding(top = 56.dp, bottom = 100.dp)
                .clip(RoundedCornerShape(18.dp)).background(if (night) Color.Black else Color(0xFFFFFDF7)),
                contentAlignment = Alignment.Center) {
                bmp?.let {
                    Image(it.asImageBitmap(), "صفحة ${p + 1}", Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
                        colorFilter = if (night) ColorFilter.colorMatrix(invert) else null)
                } ?: CircularProgressIndicator(color = C.Gold)
            }
        }
        // شريط عائم زجاجي
        val page = pager.currentPage + 1
        val onPage = Quran.surahsOnPage(page)
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).glass(CircleShape, elevation = 12.dp).padding(6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(Icons.Filled.List) { index = true }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(onPage.lastOrNull()?.let { "سورة ${it.name}" } ?: "", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("صفحة ${page.ar()} من ${r.count.ar()}", color = C.Muted, fontSize = 11.sp)
            }
            GlassIconButton(Icons.Filled.FavoriteBorder) { addFav = true }
            Spacer(Modifier.width(6.dp))
            GlassIconButton(Icons.Filled.Star, active = night) { night = !night }
        }
        if (index) SurahPickerSheet({ index = false }) { s -> index = false; scope.launch { pager.scrollToPage((s.page - 1).coerceIn(0, r.count - 1)) } }
        if (addFav) AddFavoriteSheet({ addFav = false }, presetSurahs = onPage.map { it.n })
    }
}

@Composable
private fun TextMushaf() {
    val text = rememberQuranText()
    var surah by remember { mutableIntStateOf(Store.cursor()?.surah ?: 1) }
    var picking by remember { mutableStateOf(false) }
    var actions by remember { mutableStateOf<AyahRef?>(null) }
    var tafsir by remember { mutableStateOf<AyahRef?>(null) }
    val list = rememberLazyListState()
    LaunchedEffect(surah) { list.scrollToItem(0) }
    Store.version.intValue
    Box(Modifier.fillMaxSize()) {
        if (text == null) CircularProgressIndicator(color = C.Gold, modifier = Modifier.align(Alignment.Center))
        else LazyColumn(state = list, contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 70.dp, bottom = 130.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("سورة ${Quran.surah(surah).name}", color = C.Gold, fontSize = 26.sp, fontFamily = quranFamily())
                    if (surah != 1 && surah != 9) AyahText("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", null, Modifier.fillMaxWidth(), color = C.GoldSoft)
                }
            }
            val ayahs = text.getOrNull(surah - 1).orEmpty()
            itemsIndexed(ayahs) { i, t ->
                val ref = AyahRef(surah, i + 1)
                val mem = Store.isMemorized(ref)
                val fav = Store.isFavorite(ref)
                Box(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(18.dp))
                    .background(when { fav -> C.Burgundy.copy(.28f); mem -> C.Gold.copy(.07f); else -> Color.Transparent })
                    .clickable { actions = ref }.padding(10.dp)) {
                    AyahText(t, i + 1, Modifier.fillMaxWidth())
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (surah > 1) GlassButton("السورة السابقة") { surah-- } else Spacer(Modifier)
                    if (surah < 114) GlassButton("السورة التالية", prominent = true) { surah++ }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).glass(CircleShape, elevation = 12.dp)
            .clickable { picking = true }.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon2()
            Text("سورة ${Quran.surah(surah).name} · ${Quran.surah(surah).ayahs.ar()} آية", color = Color.White, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Text("اضغط على أي آية", color = C.Muted, fontSize = 11.sp)
        }
    }
    if (picking) SurahPickerSheet({ picking = false }) { surah = it.n; picking = false }
    actions?.let { a -> AyahActionsSheet(a, { actions = null }) { actions = null; tafsir = a } }
    tafsir?.let { TafsirSheet(it) { tafsir = null } }
}

@Composable
private fun Icon2() = androidx.compose.material3.Icon(Icons.Filled.Search, null, tint = C.GoldSoft)
