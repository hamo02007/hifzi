package com.m7mdov.hifzi.ui

import android.os.Build
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val arDate = SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar"))
private fun fmtDate(t: Long) = SimpleDateFormat("d MMMM yyyy", Locale("ar")).format(Date(t)).arDigits()

// ============================ الرئيسية ============================
@Composable
fun HomeScreen(onGoMemorize: () -> Unit, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    Store.version.intValue
    val overall = Store.overallFraction()
    val task = Store.todayTask()
    var showStyles by remember { mutableStateOf(false) }
    var tafsir by remember { mutableStateOf<AyahRef?>(null) }
    val daily = remember(Store.today()) { Quran.randomAyah(Store.today().hashCode().toLong()) }
    val text = rememberQuranText()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 12.dp, bottom = 120.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("السلام عليكم 🤍", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text(arDate.format(Date()).arDigits(), color = C.Muted, fontSize = 13.sp)
            }
            GlassIconButton(Icons.Filled.Settings, onClick = onSettings)
        }
        Spacer(Modifier.height(18.dp))

        // ---- التقدم الكلي
        Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(30.dp)).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("تقدّمك في حفظ القرآن", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                Text("غيّر الشكل", color = C.GoldSoft, fontSize = 13.sp,
                    modifier = Modifier.clip(CircleShape).clickable { showStyles = true }.padding(8.dp))
            }
            Spacer(Modifier.height(14.dp))
            AnimatedContent(Store.progressStyle, label = "ps",
                transitionSpec = { (fadeIn(tween(350)) + scaleIn(initialScale = .9f)) togetherWith fadeOut(tween(200)) }) { st ->
                ProgressView(st, overall, Modifier.fillMaxWidth(), animate = !Store.reduceMotion)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat(Store.totalAyahsMemorized().ar(), "آية من ٦٢٣٦")
                Stat(Store.completedSurahs().ar(), "سورة من ١١٤")
                Stat(Store.streak().ar(), "يوم متتالي 🔥")
            }
        }
        Spacer(Modifier.height(16.dp))

        // ---- ورد النهاردة
        val todayF = if (task.target == 0) 1f else task.done.toFloat() / task.target
        Column(Modifier.fillMaxWidth().contentCard(RoundedCornerShape(30.dp)).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RingProgress(todayF.coerceAtMost(1f), size = 96)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("ورد النهاردة", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(Store.quotaLabel(), color = C.Muted, fontSize = 13.sp)
                    val first = task.ayahs.firstOrNull()
                    if (first != null) Text("من سورة ${Quran.surah(first.surah).name} · آية ${first.ayah.ar()}", color = C.GoldSoft, fontSize = 13.sp)
                    Text(
                        when {
                            task.target == 0 -> "ما شاء الله، ختمت الحفظ كله 🎉"
                            task.done > task.target -> "سابق وردك بـ ${(task.done - task.target).ar()} آية 💪"
                            task.done >= task.target -> "خلّصت ورد النهاردة ✅"
                            else -> "فاضل ${(task.target - task.done).ar()} آية"
                        }, color = Color.White, fontSize = 14.sp
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            GlassButton(if (task.done >= task.target) "أسبق بالحفظ" else "ابدأ ورد النهاردة", icon = Icons.Filled.PlayArrow,
                prominent = true, modifier = Modifier.fillMaxWidth(), onClick = onGoMemorize)
        }
        Spacer(Modifier.height(16.dp))

        // ---- آية اليوم
        Column(Modifier.fillMaxWidth().contentCard(RoundedCornerShape(30.dp)).clickable { tafsir = daily }.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text("آية اليوم", color = C.GoldSoft, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            AyahText(text?.getOrNull(daily.surah - 1)?.getOrNull(daily.ayah - 1) ?: "…", daily.ayah, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text("سورة ${Quran.surah(daily.surah).name} · رقم السورة ${daily.surah.ar()} · الآية ${daily.ayah.ar()}", color = C.Muted, fontSize = 12.sp)
            Text("اضغط للتفسير", color = C.Gold.copy(.8f), fontSize = 11.sp)
        }
    }
    if (showStyles) StylePickerSheet { showStyles = false }
    tafsir?.let { TafsirSheet(it) { tafsir = null } }
}

@Composable
private fun Stat(v: String, l: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(v, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(l, color = C.Muted, fontSize = 11.sp)
    }
}

@Composable
fun StylePickerSheet(onDismiss: () -> Unit) {
    GlassSheet(onDismiss) {
        Text("اختار شكل شريط التقدم", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Column(Modifier.verticalScroll(rememberScrollState())) {
            ProgressStyles.forEachIndexed { i, name ->
                val sel = Store.progressStyle == i
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp)
                        .then(if (sel) Modifier.glass(RoundedCornerShape(24.dp), GlassVariant.Tinted, tint = C.Burgundy) else Modifier.contentCard())
                        .clickable { Store.progressStyle = i }.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(name + if (sel) "  ✓" else "", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.heightIn(max = 160.dp)) { ProgressView(i, Store.overallFraction().coerceAtLeast(.35f), Modifier.fillMaxWidth(), animate = false) }
                }
            }
        }
    }
}

// ============================ الحفظ ============================
@Composable
fun MemorizeScreen() {
    Store.version.intValue
    val task = remember(Store.today(), Store.quotaUnit, Store.quotaValue) { Store.todayTask() }
    val text = rememberQuranText()
    val extra = remember { mutableStateListOf<AyahRef>() }
    val repeats = remember { mutableStateMapOf<AyahRef, Int>() }
    var testMode by remember { mutableStateOf(false) }
    val revealed = remember { mutableStateMapOf<AyahRef, Boolean>() }
    var tafsir by remember { mutableStateOf<AyahRef?>(null) }
    val done = Store.doneOn(Store.today())
    val list = task.ayahs + extra

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 130.dp)) {
        item {
            Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(30.dp)).padding(18.dp)) {
                Text("ورد النهاردة بس", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("${Store.quotaLabel()} · حفظت النهاردة ${done.ar()} آية", color = C.Muted, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                BarProgress(if (task.target == 0) 1f else (done.toFloat() / task.target).coerceAtMost(1f), animate = !Store.reduceMotion)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("اختبر نفسك (إخفاء الآيات)", color = Color.White, modifier = Modifier.weight(1f))
                    Switch(testMode, { testMode = it; revealed.clear() },
                        colors = SwitchDefaults.colors(checkedTrackColor = C.Gold, checkedThumbColor = Color.White))
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("💡 اضغط على الآية عشان تعدّ مرات التكرار، وعلّمها محفوظة لما تثبت.", color = C.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
        }
        if (list.isEmpty()) item {
            Text("ما شاء الله، مفيش آيات فاضلة — ختمت الحفظ كله 🎉", color = C.GoldSoft, fontSize = 18.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(30.dp))
        }
        itemsIndexed(list, key = { _, r -> r.key() }) { i, r ->
            if (i == task.ayahs.size && extra.isNotEmpty()) {
                Text("➕ حفظ إضافي (سابق وردك)", color = C.GoldSoft, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
            }
            if (i == 0 || list[i - 1].surah != r.surah) {
                Text("سورة ${Quran.surah(r.surah).name}", color = C.Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), textAlign = TextAlign.Center)
            }
            val mem = Store.isMemorized(r)
            val hidden = testMode && revealed[r] != true
            Column(
                Modifier.fillMaxWidth().padding(vertical = 6.dp).contentCard()
                    .then(if (mem) Modifier.background(C.Gold.copy(.07f)) else Modifier)
                    .clickable { if (hidden) revealed[r] = true else repeats[r] = (repeats[r] ?: 0) + 1 }
                    .padding(16.dp)
            ) {
                val t = text?.getOrNull(r.surah - 1)?.getOrNull(r.ayah - 1) ?: "…"
                Box {
                    AyahText(t, r.ayah, Modifier.fillMaxWidth()
                        .then(if (hidden) Modifier.blur(14.dp) else Modifier),
                        color = if (hidden && Build.VERSION.SDK_INT < 31) C.Ivory.copy(.04f) else C.Ivory)
                    if (hidden) Text("اضغط عشان تشوف الآية", color = C.GoldSoft, modifier = Modifier.align(Alignment.Center))
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("كررتها ${(repeats[r] ?: 0).ar()} مرة", color = C.Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    GlassIconButton(Icons.Filled.Info, Modifier.size(40.dp)) { tafsir = r }
                    Spacer(Modifier.width(8.dp))
                    val fav = Store.isFavorite(r)
                    GlassIconButton(if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, Modifier.size(40.dp), active = fav) {
                        if (fav) Store.removeFavorite(r) else Store.addFavorite(r)
                    }
                    Spacer(Modifier.width(8.dp))
                    GlassButton(if (mem) "محفوظة ✓" else "حفظتها", prominent = !mem) {
                        if (mem) Store.unmark(r) else Store.markMemorized(r)
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(14.dp))
            val allDone = list.isNotEmpty() && list.all { Store.isMemorized(it) }
            AnimatedVisibility(allDone) {
                Text("🎉 بارك الله فيك، خلّصت اللي عليك! تحب تسبق؟", color = C.GoldSoft, fontSize = 16.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
            }
            GlassButton("أسبق بالحفظ (+٥ آيات)", icon = Icons.Filled.Add, prominent = allDone, modifier = Modifier.fillMaxWidth()) {
                extra += Store.extraAyahs(5, list.toSet())
            }
        }
    }
    tafsir?.let { TafsirSheet(it) { tafsir = null } }
}

// ============================ الخطة ============================
private fun category(pages: Double) = when {
    pages < .5 -> "أقل من نصف وجه"
    pages < 1 -> "من نصف وجه لوجه"
    pages < 2 -> "من وجه لوجهين"
    pages < 5 -> "من وجهين لخمسة أوجه"
    pages < 10 -> "من خمسة لعشرة أوجه"
    else -> "أكثر من عشرة أوجه"
}

@Composable
fun PlanScreen() {
    Store.version.intValue
    var cum = 0.0
    val total = Quran.surahs.sumOf { it.pages }
    val rows = Quran.planOrder.mapIndexed { i, n -> val s = Quran.surah(n); cum += s.pages; Triple(i, s, cum / total) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 130.dp)) {
        item {
            Column(Modifier.fillMaxWidth().glass(RoundedCornerShape(30.dp)).padding(18.dp)) {
                Text("خطة الحفظ والمراجعة", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("من الأقصر إلى الأطول · ١١٤ سورة · تاريخ البداية ${fmtDate(Store.startDate)}", color = C.Muted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                BarProgress(Store.overallFraction(), animate = false)
            }
            Spacer(Modifier.height(8.dp))
        }
        itemsIndexed(rows, key = { _, r -> r.second.n }) { idx, (i, s, cumF) ->
            val cat = category(s.pages)
            if (idx == 0 || category(rows[idx - 1].second.pages) != cat) {
                val count = rows.count { category(it.second.pages) == cat }
                Text("$cat (${count.ar()} سورة)", color = C.Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                    modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
            }
            val m = Store.memorized(s.n)
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).contentCard(RoundedCornerShape(20.dp)).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(if (m >= s.ayahs) C.Gold else C.Burgundy.copy(.6f)), contentAlignment = Alignment.Center) {
                        Text((i + 1).ar(), color = Color.White, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("سورة ${s.name}", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("${m.ar()}/${s.ayahs.ar()} آية · التراكمي ${pct(cumF.toFloat())}" +
                                (Store.completedAt(s.n).takeIf { it > 0 }?.let { " · تم ${fmtDate(it)}" } ?: ""),
                            color = C.Muted, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Check("حفظ", m >= s.ayahs) { Store.setSurahFull(s.n, it) }
                    Check("مراجعة ١", Store.review(s.n, 1)) { Store.setReview(s.n, 1, it) }
                    Check("مراجعة ٢", Store.review(s.n, 2)) { Store.setReview(s.n, 2, it) }
                }
            }
        }
    }
}

@Composable
private fun Check(label: String, v: Boolean, on: (Boolean) -> Unit) {
    Row(
        Modifier.clip(CircleShape).background(if (v) C.Gold.copy(.25f) else Color.White.copy(.05f))
            .clickable { on(!v) }.padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(if (v) Icons.Filled.CheckCircle else Icons.Filled.AddCircle, null, tint = if (v) C.Gold else C.Muted, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 12.sp)
    }
}

// ============================ آياتي ============================
@Composable
fun FavoritesScreen() {
    Store.version.intValue
    val favs = Store.favorites()
    val text = rememberQuranText()
    var adding by remember { mutableStateOf(false) }
    var tafsir by remember { mutableStateOf<AyahRef?>(null) }
    var editing by remember { mutableStateOf<Favorite?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 130.dp)) {
        item {
            Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(30.dp)).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("ركن آياتي", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("الآيات اللي أثّرت فيك · ${favs.size.ar()} آية", color = C.Muted, fontSize = 13.sp)
                }
                GlassIconButton(Icons.Filled.Add, active = true) { adding = true }
            }
            Spacer(Modifier.height(10.dp))
            if (favs.isEmpty()) Text("لسه مفيش آيات هنا. سجّل آية يدويًا من زرار +، أو اضغط على أي آية وانت بتقرأ واختار «أثّرت فيّا».",
                color = C.Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp))
        }
        items(favs, key = { it.ref.key() }) { f ->
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).contentCard().padding(16.dp)) {
                AyahText(text?.getOrNull(f.ref.surah - 1)?.getOrNull(f.ref.ayah - 1) ?: "…", f.ref.ayah, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("سورة ${Quran.surah(f.ref.surah).name} (${f.ref.surah.ar()}) · الآية ${f.ref.ayah.ar()} · ${fmtDate(f.date)}",
                    color = C.GoldSoft, fontSize = 12.sp)
                if (f.note.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text("📝 ${f.note}", color = C.Ivory, fontSize = 14.sp)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton("التفسير", icon = Icons.Filled.Info) { tafsir = f.ref }
                    GlassIconButton(Icons.Filled.Edit) { editing = f }
                    GlassIconButton(Icons.Filled.Delete, tint = Color(0xFFFF6B6B)) { Store.removeFavorite(f.ref) }
                }
            }
        }
    }
    if (adding) AddFavoriteSheet({ adding = false })
    tafsir?.let { TafsirSheet(it) { tafsir = null } }
    editing?.let { f ->
        var note by remember(f) { mutableStateOf(f.note) }
        GlassSheet({ editing = null }) {
            Text("ملاحظتك على الآية", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(10.dp))
            GlassField(note, { note = it }, "اكتب اللي حسّيته", singleLine = false)
            Spacer(Modifier.height(12.dp))
            GlassButton("حفظ", prominent = true, modifier = Modifier.fillMaxWidth()) { Store.updateNote(f.ref, note); editing = null }
        }
    }
}

// ============================ الإعدادات ============================
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    Store.version.intValue
    var styles by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp).padding(bottom = 40.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(Icons.Filled.ArrowForward, onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text("الإعدادات", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))
        SettingCard("الورد اليومي") {
            GlassSegmented(listOf("بالآيات", "بالأوجه"), if (Store.quotaUnit == "ayah") 0 else 1, Modifier.fillMaxWidth()) {
                Store.quotaUnit = if (it == 0) "ayah" else "page"; Store.quotaValue = if (it == 0) 5 else 1
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(Icons.Filled.KeyboardArrowRight) { Store.quotaValue = Store.quotaValue - 1 }
                Text(Store.quotaLabel(), color = C.GoldSoft, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                GlassIconButton(Icons.Filled.KeyboardArrowLeft) { Store.quotaValue = Store.quotaValue + 1 }
            }
            Text("تغيير الورد بيعيد حساب ورد النهاردة من مكانك الحالي في الخطة.", color = C.Muted, fontSize = 11.sp)
        }
        SettingCard("شكل شريط التقدم") {
            GlassButton("الحالي: ${ProgressStyles[Store.progressStyle]} — غيّره", modifier = Modifier.fillMaxWidth()) { styles = true }
        }
        SettingCard("ودجت «آية من آياتي»") {
            GlassSegmented(listOf("من آياتي المفضلة", "من القرآن كله"), if (Store.widgetSource == "fav") 0 else 1, Modifier.fillMaxWidth()) {
                Store.widgetSource = if (it == 0) "fav" else "all"
            }
            Text("الآية بتتغير كل ربع ساعة، ولو ضغطت على الودجت بتجيب اللي بعدها.", color = C.Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
        }
        SettingCard("التفسير الافتراضي") {
            GlassSegmented(listOf("ابن كثير", "الميسر"), if (Store.tafsirSource == "ibnkathir") 0 else 1, Modifier.fillMaxWidth()) {
                Store.tafsirSource = if (it == 0) "ibnkathir" else "muyassar"
            }
        }
        SettingCard("حجم خط الآيات") {
            Slider(Store.ayahFontSize.toFloat(), { Store.ayahFontSize = it.toInt() }, valueRange = 18f..44f,
                colors = SliderDefaults.colors(thumbColor = C.Gold, activeTrackColor = C.Gold))
            AyahText("بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", null, Modifier.fillMaxWidth())
        }
        SettingCard("الأداء") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("تقليل الحركة (أخف على الجهاز)", color = Color.White, modifier = Modifier.weight(1f))
                Switch(Store.reduceMotion, { Store.reduceMotion = it }, colors = SwitchDefaults.colors(checkedTrackColor = C.Gold))
            }
        }
        SettingCard("مصادر البيانات") {
            Text("• نص المصحف بالرسم العثماني (Tanzil عبر alquran.cloud)\n• صفحات المصحف: ملف المصحف المرفق\n• تفسير ابن كثير والتفسير الميسر: مدمجين في التطبيق وشغالين أوفلاين\n• الخطة: من الأقصر للأطول (١١٤ سورة) حسب ملف الخطة",
                color = C.Muted, fontSize = 12.sp, lineHeight = 20.sp)
        }
    }
    if (styles) StylePickerSheet { styles = false }
}

@Composable
private fun SettingCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 7.dp).contentCard().padding(16.dp)) {
        Text(title, color = C.Gold, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        content()
    }
}
