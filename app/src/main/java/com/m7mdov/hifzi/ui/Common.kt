package com.m7mdov.hifzi.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun quranFamily(): FontFamily {
    val ctx = LocalContext.current
    return remember { FontFamily(androidx.compose.ui.text.font.Typeface(Quran.quranFont(ctx))) }
}

/** نص القرآن بيتحمّل في الخلفية أول مرة (عشان الأجهزة الضعيفة) */
@Composable
fun rememberQuranText(): List<List<String>>? {
    val ctx = LocalContext.current
    val st = produceState<List<List<String>>?>(null) { value = withContext(Dispatchers.IO) { Quran.allText(ctx) } }
    return st.value
}

fun ayahMarker(n: Int) = " \uFD3F${n.ar()}\uFD3E"

@Composable
fun AyahText(text: String, number: Int?, modifier: Modifier = Modifier, size: Int = Store.ayahFontSize, color: Color = C.Ivory, center: Boolean = true) {
    Text(
        text + (number?.let { ayahMarker(it) } ?: ""),
        modifier = modifier,
        style = TextStyle(fontFamily = quranFamily(), fontSize = size.sp, lineHeight = (size * 1.95).sp, color = color,
            textAlign = if (center) TextAlign.Center else TextAlign.Justify, textDirection = TextDirection.Rtl)
    )
}

fun copyText(ctx: Context, t: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("آية", t))
    Toast.makeText(ctx, "اتنسخت", Toast.LENGTH_SHORT).show()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xF2141417),
        scrimColor = Color.Black.copy(.55f),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = { Box(Modifier.padding(10.dp).size(44.dp, 5.dp).clip(CircleShape).background(Color.White.copy(.35f))) }
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), content = content)
    }
}

/** شيت التفسير: ابن كثير / الميسر من قاعدة البيانات الموجودة جوا التطبيق */
@Composable
fun TafsirSheet(ref: AyahRef, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var src by remember { mutableIntStateOf(if (Store.tafsirSource == "muyassar") 1 else 0) }
    val sources = listOf("ibnkathir", "muyassar")
    val text by produceState<String?>(null, src, ref) {
        value = null
        value = withContext(Dispatchers.IO) { Quran.tafsir(ctx, sources[src], ref) }
    }
    val ayah = remember(ref) { Quran.ayah(ctx, ref) }
    GlassSheet(onDismiss) {
        Text("سورة ${Quran.surah(ref.surah).name} · الآية ${ref.ayah.ar()}", color = C.GoldSoft, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(10.dp))
        AyahText(ayah, ref.ayah, Modifier.fillMaxWidth().contentCard().padding(16.dp), size = 24)
        Spacer(Modifier.height(12.dp))
        GlassSegmented(listOf("تفسير ابن كثير", "التفسير الميسر"), src, Modifier.fillMaxWidth()) { src = it }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 420.dp).verticalScroll(rememberScrollState())) {
            when {
                text == null -> CircularProgressIndicator(color = C.Gold, modifier = Modifier.align(Alignment.Center))
                text!!.isBlank() -> Text("التفسير مش متاح للآية دي في قاعدة البيانات.", color = C.Muted)
                else -> Text(text!!, color = C.Ivory, fontSize = 16.sp, lineHeight = 28.sp, textAlign = TextAlign.Justify)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val fav = remember(Store.version.intValue) { Store.isFavorite(ref) }
            GlassButton(if (fav) "في آياتي" else "أثّرت فيّا", icon = if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, prominent = !fav) {
                if (fav) Store.removeFavorite(ref) else Store.addFavorite(ref)
            }
            GlassButton("نسخ", icon = Icons.Filled.Share) { copyText(ctx, "${ayah} ﴿${Quran.surah(ref.surah).name}: ${ref.ayah.ar()}﴾") }
        }
    }
}

/** أكشنز الآية لما تضغط عليها وانت بتقرأ */
@Composable
fun AyahActionsSheet(ref: AyahRef, onDismiss: () -> Unit, onTafsir: () -> Unit) {
    val ctx = LocalContext.current
    val v = Store.version.intValue
    val fav = remember(v) { Store.isFavorite(ref) }
    val mem = remember(v) { Store.isMemorized(ref) }
    val ayah = remember(ref) { Quran.ayah(ctx, ref) }
    GlassSheet(onDismiss) {
        Text("سورة ${Quran.surah(ref.surah).name} · الآية ${ref.ayah.ar()}", color = C.GoldSoft, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        AyahText(ayah, ref.ayah, Modifier.fillMaxWidth().contentCard().padding(14.dp), size = 22)
        Spacer(Modifier.height(14.dp))
        ActionRow(if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, if (fav) "شيلها من آياتي" else "الآية دي أثّرت فيّا النهاردة") {
            if (fav) Store.removeFavorite(ref) else Store.addFavorite(ref)
        }
        ActionRow(Icons.Filled.Info, "التفسير (ابن كثير / الميسر)") { onTafsir() }
        ActionRow(if (mem) Icons.Filled.Clear else Icons.Filled.CheckCircle, if (mem) "إلغاء علامة الحفظ" else "علّمها محفوظة (هي واللي قبلها في السورة)") {
            if (mem) Store.unmark(ref) else Store.markMemorized(ref)
        }
        ActionRow(Icons.Filled.Share, "نسخ الآية") { copyText(ctx, ayah) }
    }
}

@Composable
fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick)
            .background(Color.White.copy(.05f)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = C.Gold); Spacer(Modifier.width(12.dp)); Text(text, color = Color.White, fontSize = 15.sp)
    }
}

/** اختيار سورة */
@Composable
fun SurahPickerSheet(onDismiss: () -> Unit, highlight: List<Int> = emptyList(), onPick: (Surah) -> Unit) {
    var q by remember { mutableStateOf("") }
    GlassSheet(onDismiss) {
        Text("اختار السورة", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        GlassField(q, { q = it }, "ابحث باسم السورة أو رقمها")
        Spacer(Modifier.height(8.dp))
        val list = Quran.surahs.filter { q.isBlank() || it.name.contains(q.trim()) || it.n.toString() == q.trim() }
            .sortedBy { if (it.n in highlight) 0 else 1 }
        LazyColumn(Modifier.heightIn(max = 460.dp)) {
            items(list, key = { it.n }) { s ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (s.n in highlight) C.Gold.copy(.14f) else Color.White.copy(.04f))
                        .clickable { onPick(s) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(C.Burgundy.copy(.6f)), contentAlignment = Alignment.Center) {
                        Text(s.n.ar(), color = Color.White, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("سورة ${s.name}", color = Color.White, modifier = Modifier.weight(1f), fontSize = 16.sp)
                    Text("${s.ayahs.ar()} آية", color = C.Muted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun GlassField(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, singleLine: Boolean = true, number: Boolean = false) {
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth(), placeholder = { Text(hint, color = C.Muted) }, singleLine = singleLine,
        shape = RoundedCornerShape(20.dp),
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = C.Gold,
            focusedBorderColor = C.Gold, unfocusedBorderColor = Color.White.copy(.2f),
            focusedContainerColor = Color.White.copy(.06f), unfocusedContainerColor = Color.White.copy(.04f)
        )
    )
}

/** إضافة آية أثّرت فيّا يدويًا: سورة + رقم آية + ملاحظة */
@Composable
fun AddFavoriteSheet(onDismiss: () -> Unit, presetSurahs: List<Int> = emptyList()) {
    val ctx = LocalContext.current
    var surah by remember { mutableStateOf(Quran.surah(presetSurahs.lastOrNull() ?: 1)) }
    var ayah by remember { mutableIntStateOf(1) }
    var note by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    val ref = AyahRef(surah.n, ayah.coerceIn(1, surah.ayahs))
    val text = remember(ref) { Quran.ayah(ctx, ref) }
    GlassSheet(onDismiss) {
        Text("سجّل آية أثّرت فيك", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassButton("سورة ${surah.name}", icon = Icons.Filled.List, modifier = Modifier.weight(1f)) { picking = true }
            Spacer(Modifier.width(10.dp))
            GlassIconButton(Icons.Filled.KeyboardArrowRight) { ayah = (ayah - 1).coerceAtLeast(1) }
            Text(ayah.ar(), color = C.GoldSoft, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp))
            GlassIconButton(Icons.Filled.KeyboardArrowLeft) { ayah = (ayah + 1).coerceAtMost(surah.ayahs) }
        }
        Spacer(Modifier.height(4.dp))
        Slider(ayah.toFloat(), { ayah = it.toInt() }, valueRange = 1f..surah.ayahs.toFloat().coerceAtLeast(1.0001f),
            colors = SliderDefaults.colors(thumbColor = C.Gold, activeTrackColor = C.Gold, inactiveTrackColor = Color.White.copy(.15f)))
        AyahText(text, ref.ayah, Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()).contentCard().padding(14.dp), size = 22)
        Spacer(Modifier.height(10.dp))
        GlassField(note, { note = it }, "ليه أثّرت فيك؟ (اختياري)", singleLine = false)
        Spacer(Modifier.height(12.dp))
        GlassButton("حفظ في آياتي", icon = Icons.Filled.Favorite, prominent = true, modifier = Modifier.fillMaxWidth()) {
            Store.addFavorite(ref, note); onDismiss()
        }
    }
    if (picking) SurahPickerSheet({ picking = false }, presetSurahs) { surah = it; ayah = 1; picking = false }
}
