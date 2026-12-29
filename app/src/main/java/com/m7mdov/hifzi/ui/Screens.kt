package com.m7mdov.hifzi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun fmtDate(t: Long) = SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(t)).arDigits()

/** عنوان الصفحة بخط المصحف ولون ذهبي بني (زي «الختمة») */
@Composable
fun PageTitle(text: String, sub: String? = null) {
    val p = LocalPalette.current
    Column(Modifier.padding(horizontal = 6.dp)) {
        Text(text, style = TextStyle(fontFamily = quranFamily(), fontSize = 32.sp, lineHeight = 50.sp, color = p.title))
        if (sub != null) Text(sub, style = T.subhead, color = p.text2)
    }
}

fun statusLine(d: UserData): String = when {
    d.wird.isEmpty() -> "ختمت الخطة كلها"
    d.wirdDone() >= d.wird.size && d.wird.size > d.wirdBase -> "سبقت وردك ما شاء الله"
    d.wirdBaseDone() >= d.wirdBase -> "خلّصت ورد النهاردة"
    else -> "فاضل ${(d.wirdBase - d.wirdBaseDone()).ar()} آية"
}

// =================== ورد اليوم (الرئيسية) ===================
@Composable
fun HomeContent(d: UserData, top: Dp, onOpenWird: () -> Unit, onTafsir: (AyahRef) -> Unit, onStyle: () -> Unit) {
    val p = LocalPalette.current
    val overall = remember(d.memorized) { d.overall() }
    val today = rememberUpdatedState(d.todayFraction())
    val daily = remember(d.day) { Quran.randomAyah(d.day.hashCode().toLong() * 31 + 7) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item(key = "t") { PageTitle("ورد اليوم", remember(d.day) { SimpleDateFormat("EEEE، d MMMM", Locale("ar")).format(Date()).arDigits() }) }
        item(key = "today", contentType = "card") {
            SandCard(Modifier.fillMaxWidth(), 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ring(today, 92.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("حفظ النهاردة", style = T.title3, color = p.title)
                        Text(quotaLabel(d.settings.quotaQ), style = T.footnote, color = p.text2)
                        d.wird.firstOrNull()?.let { Text("سورة ${Quran.surah(it.surah).name} · ${d.wirdPages().size.ar()} صفحة", style = T.subhead, color = p.text) }
                        Text(statusLine(d), style = T.footnote, color = p.accent)
                    }
                }
                Spacer(Modifier.height(16.dp))
                PillButton("افتح صفحات ورد النهاردة", Modifier.fillMaxWidth(), Icons.Filled.PlayArrow, onClick = onOpenWird)
            }
        }
        item(key = "all", contentType = "card") {
            SandCard(Modifier.fillMaxWidth(), 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("تقدّمك في الحفظ", style = T.title3, color = p.title, modifier = Modifier.weight(1f))
                    Text("غيّر الشكل", style = T.subhead, color = p.text2, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onStyle).padding(8.dp))
                }
                Spacer(Modifier.height(12.dp))
                ProgressView(d.settings.progressStyle, overall, d.memorized, Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat(d.totalAyahs().ar(), "آية من ٦٢٣٦"); Stat(d.completedSurahs().ar(), "سورة من ١١٤"); Stat(d.streak.ar(), "يوم متتالي")
                }
            }
        }
        item(key = "daily", contentType = "card") {
            SandCard(Modifier.fillMaxWidth(), 18.dp, onClick = { onTafsir(daily) }) {
                Text("آية اليوم", style = T.title3, color = p.title, modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(8.dp))
                Text(Quran.text(daily) + " ﴿${daily.ayah.ar()}﴾", Modifier.fillMaxWidth(),
                    style = TextStyle(fontFamily = quranFamily(), fontSize = 24.sp, lineHeight = 46.sp, color = p.text, textAlign = TextAlign.Center, textDirection = TextDirection.Rtl))
                Text("سورة ${Quran.surah(daily.surah).name} · رقمها ${daily.surah.ar()} · الآية ${daily.ayah.ar()}", style = T.footnote, color = p.text3,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable private fun Stat(v: String, l: String) {
    val p = LocalPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(v, style = T.title2, color = p.text); Text(l, style = T.caption, color = p.text3) }
}

// =================== الختمة ===================
@Composable
fun KhatmaContent(d: UserData, top: Dp, onNew: () -> Unit, onRead: (Int) -> Unit, onDone: (Int) -> Unit, onEnd: () -> Unit) {
    val p = LocalPalette.current
    val k = d.khatma
    if (k == null) {
        Box(Modifier.fillMaxSize().padding(top = top), contentAlignment = Alignment.Center) {
            EmptyState(Icons.Filled.Menu, "لا توجد ختمات حتى الآن", "أنشئ خطة قراءة، وسيتم توزيع صفحات القرآن يوميًا بدون كسور حسب المدة المتاحة.", "إضافة ختمة جديدة", onNew)
        }
        return
    }
    val f = rememberUpdatedState(k.done.toFloat() / k.days)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(key = "t") { PageTitle("الختمة", "بدأت ${fmtDate(k.start)} · ${k.days.ar()} يوم") }
        item(key = "now") {
            SandCard(Modifier.fillMaxWidth(), 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ring(f, 92.dp); Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        if (k.finished) Text("ختمت ما شاء الله 🤍", style = T.title3, color = p.title)
                        else {
                            val r = k.range(k.done)
                            Text("ورد اليوم ${(k.done + 1).ar()}", style = T.title3, color = p.title)
                            Text("من صفحة ${r.first.ar()} لـ ${r.last.ar()}", style = T.headline, color = p.text)
                            Text("سورة ${Quran.surah(Quran.firstSurahOnPage(r.first)).name}", style = T.footnote, color = p.text2)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (!k.finished) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("اقرأ", Modifier.weight(1f), Icons.Filled.PlayArrow) { onRead(k.range(k.done).first) }
                    PillButton("خلّصته", Modifier.weight(1f), Icons.Filled.Check, filled = false) { onDone(k.done + 1) }
                } else PillButton("ختمة جديدة", Modifier.fillMaxWidth(), Icons.Filled.Add, onClick = onNew)
            }
        }
        item(key = "h") { SectionTitle("الأوراد") }
        items(k.days, key = { it }, contentType = { "d" }) { i ->
            val r = k.range(i); val done = i < k.done
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (i == k.done) p.surface else p.bg)
                .clickable { onRead(r.first) }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(if (done) p.accent else p.surface2).clickable { onDone(if (done) i else i + 1) },
                    contentAlignment = Alignment.Center) { if (done) Icon(Icons.Filled.Check, "تم", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(18.dp)) }
                Spacer(Modifier.width(12.dp))
                Text("اليوم ${(i + 1).ar()}", style = T.headline, color = p.text, modifier = Modifier.weight(1f))
                Text("صفحة ${r.first.ar()}–${r.last.ar()}", style = T.subhead, color = p.text3)
            }
        }
        item(key = "end") { TextButton(onEnd, Modifier.fillMaxWidth()) { Text("إنهاء الختمة", color = p.danger) } }
    }
}

// =================== آياتي ===================
@Composable
fun FavoritesContent(d: UserData, top: Dp, onAdd: () -> Unit, onTafsir: (AyahRef) -> Unit, onEdit: (Favorite) -> Unit, onRemove: (AyahRef) -> Unit) {
    val p = LocalPalette.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "t") { PageTitle("آياتي", "الآيات اللي أثّرت فيك · ${d.favorites.size.ar()} آية") }
        if (d.favorites.isEmpty()) item(key = "e") {
            EmptyState(Icons.Filled.FavoriteBorder, "لسه مفيش آيات", "اضغط على أي آية وانت بتقرأ واختار «أثّرت فيّا»، أو سجّلها بإيدك.", "سجّل آية", onAdd)
        } else item(key = "add") { PillButton("سجّل آية", Modifier.fillMaxWidth(), Icons.Filled.Add, filled = false, onClick = onAdd) }
        items(d.favorites, key = { it.ref.key() }, contentType = { "f" }) { f ->
            SandCard(Modifier.fillMaxWidth()) {
                Text(Quran.text(f.ref) + " ﴿${f.ref.ayah.ar()}﴾", Modifier.fillMaxWidth(),
                    style = TextStyle(fontFamily = quranFamily(), fontSize = 22.sp, lineHeight = 44.sp, color = p.text, textAlign = TextAlign.Center, textDirection = TextDirection.Rtl))
                Text("سورة ${Quran.surah(f.ref.surah).name} (${f.ref.surah.ar()}) · الآية ${f.ref.ayah.ar()} · ${fmtDate(f.date)}", style = T.footnote, color = p.title)
                if (f.note.isNotBlank()) { Spacer(Modifier.height(6.dp)); Text(f.note, style = T.callout, color = p.text) }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallAction(Icons.Filled.Info, "التفسير") { onTafsir(f.ref) }
                    SmallAction(Icons.Filled.Edit, "ملاحظة") { onEdit(f) }
                    SmallAction(Icons.Filled.Delete, "حذف") { onRemove(f.ref) }
                }
            }
        }
    }
}

// =================== المزيد ===================
@Composable
fun MoreContent(d: UserData, top: Dp, onKhatma: () -> Unit, onBookmark: () -> Unit, onSurah: (Int) -> Unit, onPlan: () -> Unit,
                onSettings: () -> Unit, onNews: () -> Unit, onNewKhatma: () -> Unit, onReminder: (Boolean) -> Unit) {
    val p = LocalPalette.current
    val k = d.khatma
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 120.dp)) {
        item(key = "t") { PageTitle("المزيد") }
        item(key = "k") {
            SectionTitle("الختمة الحالية")
            ListGroup {
                ListRow(Icons.Filled.KeyboardArrowRight, "الأوراد السابقة", count = k?.done ?: 0, onClick = onKhatma)
                ListRow(Icons.Filled.KeyboardArrowLeft, "الأوراد القادمة", count = k?.let { it.days - it.done } ?: 0, onClick = onKhatma)
                ListRow(Icons.Filled.Star, "الفاصل", sub = if (d.bookmark > 0) "صفحة ${d.bookmark.ar()} · سورة ${Quran.surah(Quran.firstSurahOnPage(d.bookmark)).name}" else "لسه ما حطّيتش فاصل", onClick = onBookmark)
            }
        }
        item(key = "s") {
            SectionTitle("سنن قرآنية")
            ListGroup {
                ListRow(Icons.Filled.Star, "سورة الكهف", sub = "يوم الجمعة") { onSurah(18) }
                ListRow(Icons.Filled.Favorite, "سورة الملك", sub = "كل ليلة") { onSurah(67) }
                ListRow(Icons.Filled.Home, "سورة البقرة") { onSurah(2) }
            }
        }
        item(key = "h") {
            SectionTitle("الحفظ")
            ListGroup {
                ListRow(Icons.Filled.DateRange, "خطة الحفظ", sub = "من الأقصر للأطول · ١١٤ سورة", onClick = onPlan)
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Notifications, null, tint = p.accent, modifier = Modifier.size(26.dp)); Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("المنبّه اليومي", style = T.body, color = p.text)
                        Text("الساعة ${d.settings.reminderHour.ar()}:٠٠ لو الورد لسه ما خلصش", style = T.footnote, color = p.text3)
                    }
                    Switch(d.settings.reminder, onReminder, colors = SwitchDefaults.colors(checkedTrackColor = p.accent))
                }
            }
        }
        item(key = "e") {
            SectionTitle("الإعدادات")
            ListGroup {
                ListRow(Icons.Filled.Add, "بدء ختمة جديدة", onClick = onNewKhatma)
                ListRow(Icons.Filled.Settings, "إعدادات القراءة والشكل", onClick = onSettings)
                ListRow(Icons.Filled.Info, "الجديد في التطبيق", onClick = onNews)
            }
        }
    }
}

// =================== الخطة ===================
private fun category(pg: Double) = when { pg < .5 -> "أقل من نصف وجه"; pg < 1 -> "من نصف وجه لوجه"; pg < 2 -> "من وجه لوجهين"; pg < 5 -> "من وجهين لخمسة أوجه"; pg < 10 -> "من خمسة لعشرة أوجه"; else -> "أكثر من عشرة أوجه" }
@Immutable private data class PlanRow(val index: Int, val s: Surah, val header: String?)
private val planRows by lazy {
    val cats = Quran.planOrder.map { category(Quran.surah(it).pages) }
    Quran.planOrder.mapIndexed { i, n -> PlanRow(i, Quran.surah(n), if (i == 0 || cats[i - 1] != cats[i]) "${cats[i]} (${cats.count { it == cats[i] }.ar()} سورة)" else null) }
}

@Composable
fun PlanContent(d: UserData, top: Dp, onFull: (Int, Boolean) -> Unit, onReview: (Int, Int, Boolean) -> Unit) {
    val p = LocalPalette.current
    val overall = rememberUpdatedState(remember(d.memorized) { d.overall() })
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = top, bottom = 60.dp)) {
        item(key = "t") { Column { PageTitle("خطة الحفظ", "من الأقصر للأطول · بدأت ${fmtDate(d.startDate)}"); Spacer(Modifier.height(10.dp)); Bar(overall) } }
        items(planRows, key = { it.s.n }, contentType = { "r" }) { row -> PlanItem(row, d, onFull, onReview) }
    }
}

@Composable
private fun PlanItem(row: PlanRow, d: UserData, onFull: (Int, Boolean) -> Unit, onReview: (Int, Int, Boolean) -> Unit) {
    val p = LocalPalette.current; val s = row.s; val m = d.memorized[s.n - 1]; val full = m >= s.ayahs
    Column {
        row.header?.let { SectionTitle(it) }
        SandCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), 12.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(if (full) p.accent else p.surface2), contentAlignment = Alignment.Center) {
                    Text((row.index + 1).ar(), style = T.footnote, color = if (full) androidx.compose.ui.graphics.Color.White else p.text)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("سورة ${s.name}", style = T.headline, color = p.text)
                    val at = d.doneAt[s.n - 1]
                    Text("${m.ar()}/${s.ayahs.ar()} آية" + (if (at > 0) " · تم ${fmtDate(at)}" else ""), style = T.caption, color = p.text3)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("حفظ", full) { onFull(s.n, it) }
                Chip("مراجعة ١", d.review1[s.n - 1]) { onReview(s.n, 1, it) }
                Chip("مراجعة ٢", d.review2[s.n - 1]) { onReview(s.n, 2, it) }
            }
        }
    }
}

@Composable private fun Chip(label: String, v: Boolean, on: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp)).background(if (v) p.accentSoft else p.surface2).clickable { on(!v) }.padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(if (v) Icons.Filled.CheckCircle else Icons.Filled.AddCircle, null, tint = if (v) p.accent else p.text3, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp)); Text(label, style = T.footnote, color = p.text)
    }
}

// =================== الإعدادات ===================
@Composable
fun SettingsContent(d: UserData, top: Dp, coverage: String, onChange: ((Settings) -> Settings) -> Unit, onStyle: () -> Unit) {
    val p = LocalPalette.current; val s = d.settings
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 60.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item(key = "t") { PageTitle("الإعدادات") }
        item(key = "w") { Group("ورد الحفظ اليومي") {
            val opts = listOf(1, 2, 4, 8, 12)
            Segmented(listOf("ربع", "نص", "وجه", "وجهين", "٣ أوجه"), opts.indexOf(s.quotaQ).coerceAtLeast(0), Modifier.fillMaxWidth()) { i -> onChange { it.copy(quotaQ = opts[i]) } }
        } }
        item(key = "r") { Group("القراءة") {
            Text("لون خلفية المصحف", style = T.body, color = p.text); Spacer(Modifier.height(8.dp))
            Segmented(listOf("أبيض", "كريمي", "أسود"), s.paper, Modifier.fillMaxWidth()) { i -> onChange { it.copy(paper = i) } }
            Spacer(Modifier.height(12.dp))
            Text("حجم الخط: ${s.fontSize.ar()} (أو كبّر بإصبعين على الصفحة)", style = T.body, color = p.text)
            Slider(s.fontSize.toFloat(), { v -> onChange { it.copy(fontSize = v.toInt()) } }, valueRange = 18f..44f, colors = SliderDefaults.colors(thumbColor = p.button, activeTrackColor = p.button))
            Text(BASMALA, Modifier.fillMaxWidth(), style = TextStyle(fontFamily = quranFamily(), fontSize = s.fontSize.sp, color = p.text, textAlign = TextAlign.Center))
            Spacer(Modifier.height(10.dp))
            Text("التفسير الافتراضي", style = T.body, color = p.text); Spacer(Modifier.height(8.dp))
            Segmented(listOf("الميسر", "ابن كثير"), if (s.tafsir == "ibnkathir") 1 else 0, Modifier.fillMaxWidth()) { i -> onChange { it.copy(tafsir = if (i == 0) "muyassar" else "ibnkathir") } }
        } }
        item(key = "l") { Group("الشكل") {
            Segmented(listOf("حسب الجهاز", "فاتح", "ليلي"), listOf("system", "light", "dark").indexOf(s.theme).coerceAtLeast(0), Modifier.fillMaxWidth()) { i -> onChange { it.copy(theme = listOf("system", "light", "dark")[i]) } }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("شريط التقدّم: ${ProgressStyles[s.progressStyle.coerceIn(0, ProgressStyles.size - 1)]}", style = T.body, color = p.text, modifier = Modifier.weight(1f))
                SmallAction(null, "غيّر", onClick = onStyle)
            }
            Spacer(Modifier.height(10.dp))
            Text("الزجاج", style = T.body, color = p.text); Spacer(Modifier.height(8.dp))
            Segmented(listOf("تلقائي", "كامل", "موفّر"), listOf("auto", "full", "saver").indexOf(s.glass).coerceAtLeast(0), Modifier.fillMaxWidth()) { i -> onChange { it.copy(glass = listOf("auto", "full", "saver")[i]) } }
            Toggle("تقليل الشفافية", s.reduceTransparency) { v -> onChange { it.copy(reduceTransparency = v) } }
            Toggle("تقليل الحركة", s.reduceMotion) { v -> onChange { it.copy(reduceMotion = v) } }
        } }
        item(key = "wd") { Group("ودجت «آية من آياتي»") {
            Segmented(listOf("من آياتي", "من القرآن كله"), if (s.widgetSource == "fav") 0 else 1, Modifier.fillMaxWidth()) { i -> onChange { it.copy(widgetSource = if (i == 0) "fav" else "all") } }
        } }
        item(key = "rem") { Group("المنبّه اليومي") {
            Toggle("فعّل المنبّه", s.reminder) { v -> onChange { it.copy(reminder = v) } }
            Text("الساعة ${s.reminderHour.ar()}:٠٠", style = T.body, color = p.text)
            Slider(s.reminderHour.toFloat(), { v -> onChange { it.copy(reminderHour = v.toInt()) } }, valueRange = 0f..23f, steps = 22, colors = SliderDefaults.colors(thumbColor = p.button, activeTrackColor = p.button))
        } }
        item(key = "src") { Group("المصادر") {
            Text("• نص المصحف بالرسم العثماني وترقيم صفحات مصحف المدينة: alquran.cloud\n• التفسير الميسر: alquran.cloud\n• تفسير ابن كثير: spa5k/tafsir_api\n• الخط: Amiri Quran\n$coverage", style = T.footnote, color = p.text2)
        } }
    }
}

@Composable private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column { SectionTitle(title); SandCard(Modifier.fillMaxWidth(), content = content) }
}
@Composable private fun Toggle(label: String, v: Boolean, on: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = T.body, color = p.text, modifier = Modifier.weight(1f))
        Switch(v, on, colors = SwitchDefaults.colors(checkedTrackColor = p.accent))
    }
}

// =================== الجديد في التطبيق (صفحات تعريف) ===================
@Immutable data class NewsPage(val icon: ImageVector, val title: String, val lines: List<String>, val kind: String = "تحديث")

val News = listOf(
    NewsPage(Icons.Filled.Menu, "مصحف المدينة كامل", listOf("المصحف كامل بالرسم العثماني على ٦٠٤ صفحة زي المطبوع، بإطار وأشرطة سور.", "أرقام الآيات في دواير خضرا، واضغط على أي آية لأدواتها.", "بيشتغل من غير إنترنت."), "مرحبًا"),
    NewsPage(Icons.Filled.Search, "تكبير الخط بإصبعين", listOf("حط صباعين على الصفحة وبعّد بينهم: الخط يكبر والكلام يترتب من جديد.", "قرّب بينهم يصغر، والحجم بيفضل زي ما سبته.")),
    NewsPage(Icons.Filled.Settings, "لون الخلفية", listOf("من الترس فوق اختار: أبيض أو كريمي أو أسود.", "الألوان هادية ومريحة للعين في القراءة الطويلة.")),
    NewsPage(Icons.Filled.PlayArrow, "ورد الحفظ بالصفحات", listOf("بيفتحلك صفحات ورد النهاردة بس، والآيات المطلوبة متعلّم عليها.", "تقدر «تسبق» وتزوّد ورد زيادة وقت ما تحب.", "زرار الإخفاء عشان تختبر نفسك.")),
    NewsPage(Icons.Filled.DateRange, "الختمة", listOf("اختار المدة، والصفحات تتوزع على الأيام صفحات كاملة من غير كسور.", "الأوراد السابقة والقادمة والفاصل في «المزيد».")),
    NewsPage(Icons.Filled.Info, "التفسير", listOf("التفسير الميسر وتفسير ابن كثير جوه التطبيق.", "اضغط على أي آية واختار التفسير.")),
    NewsPage(Icons.Filled.Favorite, "آياتي", listOf("سجّل الآية اللي أثّرت فيك من المصحف مباشرة أو بإيدك، ومعاها ملاحظتك.")),
    NewsPage(Icons.Filled.Home, "الودجتس", listOf("آية من آياتي (أو من القرآن كله) بتتغير كل ربع ساعة.", "تقدّمك الكلي، وتقدّم ورد النهاردة.", "آية اليوم بالرسم العثماني مع اسم السورة ورقمها.")),
)

@Composable
fun WhatsNewScreen(onDone: () -> Unit) {
    val p = LocalPalette.current
    val pager = rememberPagerState { News.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == News.size - 1
    Box(Modifier.fillMaxSize().background(p.bg).systemBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${(pager.currentPage + 1).ar()} / ${News.size.ar()}", style = T.headline, color = p.text2, modifier = Modifier.weight(1f))
                if (!last) Text("تخطَّ", style = T.headline, color = p.text2, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onDone).padding(8.dp))
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), key = { it }) { i ->
                val pg = News[i]
                Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fmtDate(System.currentTimeMillis()), style = T.subhead, color = p.text2,
                        modifier = Modifier.background(p.surface2, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 5.dp))
                    Spacer(Modifier.height(16.dp))
                    IconHalo(pg.icon, size = 220.dp)
                    Spacer(Modifier.height(18.dp))
                    Text(pg.kind, style = T.subhead, color = p.text3)
                    Text(pg.title, style = T.title2.copy(fontSize = 26.sp), color = p.title, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(14.dp))
                    pg.lines.forEach { FeatureLine(it) }
                }
            }
            LinearProgressIndicator({ (pager.currentPage + 1f) / News.size }, Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = p.button, trackColor = p.surface2, drawStopIndicator = {})
            Row(Modifier.fillMaxWidth().padding(22.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                PillButton("السابق", icon = null, filled = false, enabled = pager.currentPage > 0) { scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) } }
                PillButton(if (last) "ابدأ" else "التالي", icon = if (last) Icons.Filled.Check else Icons.Filled.KeyboardArrowLeft) {
                    if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }
            }
        }
        RingBadge((pager.currentPage + 1f) / News.size, Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 120.dp))
    }
}
