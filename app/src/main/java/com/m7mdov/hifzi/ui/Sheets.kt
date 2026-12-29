package com.m7mdov.hifzi.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun copyText(ctx: Context, t: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("ayah", t))
    Toast.makeText(ctx, "اتنسخت", Toast.LENGTH_SHORT).show()
}

@Composable
fun AyahQuote(r: AyahRef, size: Int = 22) {
    val p = LocalPalette.current
    Text(Quran.text(r) + " ﴿${r.ayah.ar()}﴾",
        modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp).verticalScroll(rememberScrollState()).background(p.surface, RoundedCornerShape(16.dp)).padding(14.dp),
        style = TextStyle(fontFamily = quranFamily(), fontSize = size.sp, lineHeight = (size * 1.9f).sp, color = p.text, textAlign = TextAlign.Center, textDirection = TextDirection.Rtl))
}

@Composable
fun TafsirSheet(ref: AyahRef, defaultSource: String, isFav: Boolean, onToggleFav: () -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current; val ctx = LocalContext.current
    val sources = listOf("muyassar", "ibnkathir")
    var src by remember { mutableIntStateOf(sources.indexOf(defaultSource).coerceAtLeast(0)) }
    val text by produceState<String?>(null, src, ref) { value = null; value = withContext(Dispatchers.IO) { Quran.tafsir(ctx, sources[src], ref) } }
    AppSheet(onDismiss) {
        Text("سورة ${Quran.surah(ref.surah).name} · الآية ${ref.ayah.ar()}", style = T.title3, color = p.title)
        Spacer(Modifier.height(10.dp)); AyahQuote(ref); Spacer(Modifier.height(12.dp))
        Segmented(listOf("التفسير الميسر", "تفسير ابن كثير"), src, Modifier.fillMaxWidth()) { src = it }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 400.dp).verticalScroll(rememberScrollState())) {
            val t = text
            when {
                t == null -> CircularProgressIndicator(color = p.button, modifier = Modifier.align(Alignment.Center))
                t.isBlank() -> Text("مفيش تفسير للآية دي في البيانات.", style = T.callout, color = p.text2)
                else -> Text(t, style = T.body.copy(lineHeight = 30.sp), color = p.text, textAlign = TextAlign.Justify)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SmallAction(if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, if (isFav) "في آياتي" else "أثّرت فيّا", primary = !isFav, onClick = onToggleFav)
            SmallAction(Icons.Filled.Share, "نسخ") { copyText(ctx, "${Quran.text(ref)} [${Quran.surah(ref.surah).name}: ${ref.ayah.ar()}]") }
        }
    }
}

@Composable
private fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = p.accent, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(14.dp))
        Text(text, style = T.body, color = p.text)
    }
}

@Composable
fun AyahActionsSheet(ref: AyahRef, isFav: Boolean, isMemorized: Boolean, onToggleFav: () -> Unit, onTafsir: () -> Unit,
                     onMemorize: () -> Unit, onUnmark: () -> Unit, onBookmark: () -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current; val ctx = LocalContext.current
    AppSheet(onDismiss) {
        Text("سورة ${Quran.surah(ref.surah).name} · الآية ${ref.ayah.ar()}", style = T.title3, color = p.title)
        Spacer(Modifier.height(10.dp)); AyahQuote(ref); Spacer(Modifier.height(8.dp))
        ActionRow(if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, if (isFav) "شيلها من آياتي" else "الآية دي أثّرت فيّا", onToggleFav)
        ActionRow(Icons.Filled.Info, "التفسير (الميسر / ابن كثير)", onTafsir)
        if (isMemorized) ActionRow(Icons.Filled.Clear, "إلغاء الحفظ من الآية دي", onUnmark)
        else ActionRow(Icons.Filled.CheckCircle, "علّمها محفوظة (هي واللي قبلها)", onMemorize)
        ActionRow(Icons.Filled.Star, "حط الفاصل هنا", onBookmark)
        ActionRow(Icons.Filled.Share, "نسخ الآية") { copyText(ctx, Quran.text(ref)) }
    }
}

/** الفهرس: تبويب السور وتبويب الأجزاء */
@Composable
fun IndexSheet(onDismiss: () -> Unit, onPage: (Int) -> Unit) {
    val p = LocalPalette.current
    var tab by remember { mutableIntStateOf(0) }
    AppSheet(onDismiss) {
        Text("الفهرس", style = T.title2, color = p.title); Spacer(Modifier.height(10.dp))
        Segmented(listOf("السور", "الأجزاء"), tab, Modifier.fillMaxWidth()) { tab = it }
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
            if (tab == 0) items(Quran.surahs, key = { it.n }, contentType = { "s" }) { s ->
                IndexRow(s.n, "سورة ${s.name}", "${s.ayahs.ar()} آية", Quran.surahStartPage(s.n)) { onPage(Quran.surahStartPage(s.n)) }
            } else items(30, key = { 1000 + it }, contentType = { "j" }) { i ->
                IndexRow(i + 1, "الجزء ${JUZ_NAMES[i]}", null, Quran.juzStart[i + 1]) { onPage(Quran.juzStart[i + 1].coerceAtLeast(1)) }
            }
        }
    }
}

@Composable
private fun IndexRow(n: Int, title: String, sub: String?, page: Int, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).clickable(onClick = onClick).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("${n.ar()}.", style = T.headline, color = p.accent, modifier = Modifier.width(40.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = T.headline, color = p.accent)
            if (sub != null) Text(sub, style = T.caption, color = p.text3)
        }
        Text("صفحة ${page.ar()}", style = T.subhead, color = p.text3)
    }
    HorizontalDivider(color = p.stroke.copy(alpha = .6f), thickness = .5.dp)
}

@Composable
fun GoToPageSheet(current: Int, onDismiss: () -> Unit, onGo: (Int) -> Unit) {
    val p = LocalPalette.current
    var t by remember { mutableStateOf(current.toString()) }
    AppSheet(onDismiss) {
        Text("روح لصفحة", style = T.title3, color = p.title); Spacer(Modifier.height(10.dp))
        OutlinedTextField(t, { v -> t = v.filter { it.isDigit() }.take(3) }, Modifier.fillMaxWidth(), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { Text("من ١ لـ ٦٠٤") }, shape = RoundedCornerShape(14.dp))
        Spacer(Modifier.height(12.dp))
        PillButton("افتح", Modifier.fillMaxWidth()) { t.toIntOrNull()?.let { onGo(it.coerceIn(1, Quran.PAGES)) } }
    }
}

@Composable
fun AddFavoriteSheet(presetSurah: Int, onSave: (AyahRef, String) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    var surah by remember { mutableStateOf(Quran.surah(presetSurah)) }
    var ayah by remember { mutableIntStateOf(1) }
    var note by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    val ref = AyahRef(surah.n, ayah.coerceIn(1, surah.ayahs))
    AppSheet(onDismiss) {
        Text("سجّل آية أثّرت فيك", style = T.title3, color = p.title); Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SmallAction(Icons.Filled.List, "سورة ${surah.name}", Modifier.weight(1f)) { picking = !picking }
            Spacer(Modifier.width(8.dp))
            SmallAction(Icons.Filled.KeyboardArrowRight, "") { ayah = (ayah - 1).coerceAtLeast(1) }
            Text(ayah.ar(), style = T.title3, color = p.text, modifier = Modifier.padding(horizontal = 10.dp))
            SmallAction(Icons.Filled.KeyboardArrowLeft, "") { ayah = (ayah + 1).coerceAtMost(surah.ayahs) }
        }
        if (picking) LazyColumn(Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
            items(Quran.surahs, key = { it.n }) { s ->
                Text("${s.n.ar()}. سورة ${s.name}", style = T.body, color = p.text,
                    modifier = Modifier.fillMaxWidth().clickable { surah = s; ayah = 1; picking = false }.padding(12.dp))
            }
        } else {
            if (surah.ayahs > 1) Slider(ayah.toFloat(), { ayah = it.toInt().coerceIn(1, surah.ayahs) }, valueRange = 1f..surah.ayahs.toFloat(),
                colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent))
            AyahQuote(ref, 21); Spacer(Modifier.height(10.dp))
            OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), placeholder = { Text("ليه أثّرت فيك؟ (اختياري)") }, shape = RoundedCornerShape(14.dp))
            Spacer(Modifier.height(12.dp))
            PillButton("حفظ في آياتي", Modifier.fillMaxWidth(), Icons.Filled.Favorite) { onSave(ref, note) }
        }
    }
}

@Composable
fun NoteSheet(f: Favorite, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    var note by remember(f) { mutableStateOf(f.note) }
    AppSheet(onDismiss) {
        Text("ملاحظتك على الآية", style = T.title3, color = p.title); Spacer(Modifier.height(10.dp))
        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
        Spacer(Modifier.height(12.dp)); PillButton("حفظ", Modifier.fillMaxWidth()) { onSave(note) }
    }
}

/** لون الخلفية: أبيض · كريمي · أسود */
@Composable
fun PaperPicker(selected: Int, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    val p = LocalPalette.current
    Column(modifier.background(p.surface, RoundedCornerShape(18.dp)).border(1.dp, p.stroke, RoundedCornerShape(18.dp)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("لون الخلفية", style = T.subhead, color = p.text2); Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PaperSwatches.forEachIndexed { i, c ->
                Box(Modifier.size(50.dp).clip(CircleShape).background(c)
                    .border(if (i == selected) 3.dp else 1.dp, if (i == selected) p.accent else p.stroke, CircleShape).clickable { onPick(i) })
            }
        }
    }
}

@Composable
fun KhatmaSheet(onStart: (Int) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    var days by remember { mutableIntStateOf(30) }
    AppSheet(onDismiss) {
        Text("ختمة جديدة", style = T.title2, color = p.title); Spacer(Modifier.height(4.dp))
        Text("هتتوزع صفحات المصحف على الأيام صفحات كاملة من غير كسور.", style = T.callout, color = p.text2)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7, 15, 30, 60).forEach { d -> SmallAction(null, "${d.ar()} يوم", primary = days == d) { days = d } }
        }
        Spacer(Modifier.height(10.dp))
        Slider(days.toFloat(), { days = it.toInt() }, valueRange = 3f..120f, colors = SliderDefaults.colors(thumbColor = p.button, activeTrackColor = p.button))
        val min = Quran.PAGES / days; val max = (Quran.PAGES + days - 1) / days
        Text("${days.ar()} يوم · ${if (min == max) min.ar() else "${min.ar()}–${max.ar()}"} صفحة في اليوم", style = T.headline, color = p.text)
        Spacer(Modifier.height(16.dp)); PillButton("ابدأ الختمة", Modifier.fillMaxWidth(), Icons.Filled.Check) { onStart(days) }
    }
}

@Composable
fun StylePickerSheet(current: Int, fraction: Float, memorized: List<Int>, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val p = LocalPalette.current
    AppSheet(onDismiss) {
        Text("شكل شريط التقدّم", style = T.title3, color = p.title); Spacer(Modifier.height(10.dp))
        LazyColumn(Modifier.heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(ProgressStyles.size, key = { it }) { i ->
                SandCard(Modifier.fillMaxWidth().then(if (i == current) Modifier.border(2.dp, p.button, RoundedCornerShape(24.dp)) else Modifier), onClick = { onPick(i) }) {
                    Text(ProgressStyles[i] + if (i == current) "  ✓" else "", style = T.headline, color = p.text)
                    Spacer(Modifier.height(8.dp)); ProgressView(i, fraction.coerceAtLeast(.3f), memorized, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
fun CrashDialog(text: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(onDismissRequest = onDismiss, title = { Text("حصلت مشكلة المرة اللي فاتت") },
        text = { Text(text.take(3000), style = T.caption, modifier = Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton({ copyText(ctx, text); onDismiss() }) { Text("نسخ التقرير") } },
        dismissButton = { TextButton(onDismiss) { Text("إغلاق") } })
}
