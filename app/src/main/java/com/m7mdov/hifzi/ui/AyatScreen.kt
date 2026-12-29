package com.m7mdov.hifzi.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.AppState
import com.m7mdov.hifzi.data.AppStore
import com.m7mdov.hifzi.data.Ayah
import com.m7mdov.hifzi.data.QuranData
import com.m7mdov.hifzi.data.SavedAyah
import com.m7mdov.hifzi.data.Tafsir
import com.m7mdov.hifzi.data.ar
import com.m7mdov.hifzi.ui.theme.Fonts
import com.m7mdov.hifzi.ui.theme.Hx
import com.m7mdov.hifzi.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AyatScreen(
    quran: QuranData,
    state: AppState,
    store: AppStore,
    onOpenPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var addOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Ayah?>(null) }
    var editOpen by remember { mutableStateOf(false) }

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 170.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "head", contentType = "head") {
                Column(Modifier.statusBarsPadding()) {
                    LargeTitle("${state.saved.size.ar()} آية محفوظة", "آيات أثّرت فيّ")
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("إضافة آية يدويًا", Modifier.fillMaxWidth(), icon = HIcons.Plus) { addOpen = true }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "أو اضغط على أي آية وانت بتقرأ في المصحف",
                        Modifier.fillMaxWidth(), color = Hx.T2, fontSize = 13.sp, textAlign = TextAlign.Center,
                    )
                }
            }
            if (state.saved.isEmpty()) {
                item(key = "empty", contentType = "empty") {
                    FrostCard {
                        Text("لسه مفيش آيات هنا", fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("كل آية تلمس قلبك النهاردة سجّلها هنا، وهتظهرلك في الودجت.", color = Hx.T2, fontSize = 15.sp)
                    }
                }
            }
            items(state.saved, key = { it.key }, contentType = { "ayah" }) { s ->
                val a = remember(s.key) { quran.ayah(s.surah, s.ayah) }
                if (a != null) {
                    SavedAyahCard(
                        quran, a, s,
                        onOpen = { onOpenPage(a.page) },
                        onEdit = { editing = a; editOpen = true },
                        onDelete = { store.removeAyah(s.key) },
                    )
                }
            }
        }

        GlassSheet(addOpen, { addOpen = false }, title = "إضافة آية") {
            AddAyahContent(quran, state, store) { addOpen = false }
        }
        GlassSheet(editOpen, { editOpen = false }, title = "تعديل") {
            editing?.let { AyahDetails(quran, it, state, store) { editOpen = false } }
        }
    }
}

@Composable
private fun SavedAyahCard(
    quran: QuranData,
    a: Ayah,
    s: SavedAyah,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val p = LocalPalette.current
    var showTafsir by remember { mutableStateOf(false) }
    val surah = quran.surah(a.surah)
    FrostCard(Modifier.animateContentSize(Motion.smooth())) {
        AyahText(
            listOf(a), textColor = Hx.Ivory, markerColor = p.accent2, fontSize = 23.sp,
            lineHeightFactor = 2.0f, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StarNumber(surah.number.ar())
            Spacer(Modifier.width(8.dp))
            Text("سورة ${surah.name} • الآية ${a.number.ar()}", Modifier.weight(1f), color = Hx.T2, fontSize = 14.sp)
        }
        if (s.note.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f)).padding(12.dp)) {
                Text(s.note, color = Hx.Ivory, fontSize = 15.sp, lineHeight = 24.sp)
            }
        }
        if (s.tafsir != Tafsir.NONE) {
            Spacer(Modifier.height(8.dp))
            Text(
                if (showTafsir) "إخفاء ${Tafsir.label(s.tafsir)}" else "عرض ${Tafsir.label(s.tafsir)}",
                Modifier.heightIn(min = 44.dp).pressable { showTafsir = !showTafsir }.padding(vertical = 12.dp),
                color = p.accent2, fontWeight = FontWeight.Bold, fontSize = 14.sp,
            )
            if (showTafsir) TafsirText(s.tafsir, a)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton("في المصحف", Modifier.weight(1f), icon = HIcons.Book, onClick = onOpen)
            IconCircle(HIcons.Sparkle, "تعديل", onClick = onEdit)
            IconCircle(HIcons.Trash, "إزالة", onClick = onDelete)
        }
    }
}

@Composable
fun TafsirText(source: Int, a: Ayah, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val text by produceState<String?>(null, source, a.key) {
        value = withContext(Dispatchers.IO) { Tafsir.get(ctx, source, a.surah, a.number) }
    }
    Text(
        text ?: "جاري التحميل…",
        modifier.fillMaxWidth(),
        color = Hx.Ivory.copy(alpha = 0.86f), fontSize = 15.sp, lineHeight = 25.sp,
    )
}

@Composable
private fun TafsirChoice(selected: Int, onSelect: (Int) -> Unit) {
    val ctx = LocalContext.current
    val hasIk = remember { Tafsir.hasIbnKathir(ctx) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterPill("بدون", selected == Tafsir.NONE) { onSelect(Tafsir.NONE) }
        FilterPill("الميسر", selected == Tafsir.MUYASSAR) { onSelect(Tafsir.MUYASSAR) }
        if (hasIk) FilterPill("ابن كثير", selected == Tafsir.IBN_KATHIR) { onSelect(Tafsir.IBN_KATHIR) }
    }
}

/** تفاصيل آية: التفسير + ملاحظة + حفظها في «آيات أثّرت فيّ». */
@Composable
fun AyahDetails(quran: QuranData, a: Ayah, state: AppState, store: AppStore, onDone: () -> Unit) {
    val p = LocalPalette.current
    val existing = state.saved.firstOrNull { it.key == a.key }
    var tafsir by remember(a.key) { mutableIntStateOf(existing?.tafsir ?: Tafsir.MUYASSAR) }
    var note by remember(a.key) { mutableStateOf(existing?.note ?: "") }
    val surah = quran.surah(a.surah)

    Text("سورة ${surah.name} • الآية ${a.number.ar()}", color = p.accent2, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Column(Modifier.fillMaxWidth().frost(elevation = 0.dp).padding(14.dp)) {
        AyahText(listOf(a), textColor = Hx.Ivory, markerColor = p.accent2, fontSize = 23.sp, lineHeightFactor = 2.0f, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    Spacer(Modifier.height(12.dp))
    SectionLabel("التفسير")
    TafsirChoice(tafsir) { tafsir = it }
    if (tafsir != Tafsir.NONE) {
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f)).verticalScroll(rememberScrollState()).padding(12.dp)) {
            TafsirText(tafsir, a)
        }
    }
    Spacer(Modifier.height(12.dp))
    SectionLabel("ليه الآية دي أثّرت فيك؟")
    GlassField(note, { note = it }, "اكتب إحساسك (اختياري)", Modifier.fillMaxWidth())
    Spacer(Modifier.height(16.dp))
    PrimaryButton(if (existing != null) "حفظ التعديل" else "أضفها لآيات أثّرت فيّ", Modifier.fillMaxWidth(), icon = HIcons.Bookmark) {
        store.saveAyah(SavedAyah(a.surah, a.number, note.trim(), tafsir, System.currentTimeMillis()))
        onDone()
    }
    if (existing != null) {
        Spacer(Modifier.height(8.dp))
        GhostButton("إزالة من آياتي", Modifier.fillMaxWidth(), icon = HIcons.Trash) {
            store.removeAyah(a.key)
            onDone()
        }
    }
}

@Composable
private fun AddAyahContent(quran: QuranData, state: AppState, store: AppStore, onDone: () -> Unit) {
    val p = LocalPalette.current
    var surahNo by remember { mutableIntStateOf(1) }
    var ayahNo by remember { mutableIntStateOf(1) }
    var ayahText by remember { mutableStateOf("1") }
    var picking by remember { mutableStateOf(false) }
    val s = quran.surah(surahNo)

    SectionLabel("السورة")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).pressable { picking = !picking }
            .clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StarNumber(s.number.ar())
        Spacer(Modifier.width(8.dp))
        Text(s.name, Modifier.weight(1f), fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Icon(HIcons.Chevron, null, Modifier.size(20.dp), tint = Hx.T3)
    }
    if (picking) {
        Spacer(Modifier.height(6.dp))
        LazyColumn(Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.05f))) {
            items(quran.surahs, key = { it.number }, contentType = { 0 }) { item ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).pressable {
                        surahNo = item.number; ayahNo = 1; ayahText = "1"; picking = false
                    }.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(item.number.ar(), color = p.accent2, fontSize = 13.sp, modifier = Modifier.width(34.dp))
                    Text(item.name, Modifier.weight(1f), fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("${item.ayahCount.ar()} آية", color = Hx.T2, fontSize = 12.sp)
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    SectionLabel("رقم الآية (من ${s.ayahCount.ar()})")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconCircle(HIcons.Plus, "التالية") {
            ayahNo = (ayahNo + 1).coerceAtMost(s.ayahCount); ayahText = ayahNo.toString()
        }
        GlassField(
            ayahText,
            { v ->
                val digits = v.filter { it.isDigit() }.take(3)
                ayahText = digits
                digits.toIntOrNull()?.let { ayahNo = it.coerceIn(1, s.ayahCount) }
            },
            "١", Modifier.width(96.dp), singleLine = true, numeric = true,
        )
        IconCircle(HIcons.Minus, "السابقة") {
            ayahNo = (ayahNo - 1).coerceAtLeast(1); ayahText = ayahNo.toString()
        }
    }
    Spacer(Modifier.height(14.dp))
    val a = quran.ayah(surahNo, ayahNo)
    if (a != null) {
        AyahDetails(quran, a, state, store, onDone)
    }
}
