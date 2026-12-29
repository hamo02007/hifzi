package com.m7mdov.hifzi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.AppState
import com.m7mdov.hifzi.data.AppStore
import com.m7mdov.hifzi.data.QuranData
import com.m7mdov.hifzi.data.ar
import com.m7mdov.hifzi.ui.theme.Fonts
import com.m7mdov.hifzi.ui.theme.Hx
import com.m7mdov.hifzi.ui.theme.IslamicPalettes
import com.m7mdov.hifzi.ui.theme.LocalPalette
import com.m7mdov.hifzi.ui.theme.ReadingModes
import com.m7mdov.hifzi.update.UpdateChecker
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    quran: QuranData,
    state: AppState,
    store: AppStore,
    onWhatsNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    var startOpen by remember { mutableStateOf(false) }
    var aboutOpen by remember { mutableStateOf(false) }

    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 18.dp, bottom = 170.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LargeTitle("خصّص حفظي على مزاجك", "المزيد")

            // ── خطة الحفظ ──
            SectionLabel("خطة الحفظ")
            FrostCard {
                Text("عدد الصفحات كل يوم", fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3, 4, 5).forEach { n ->
                        FilterPill(n.ar(), state.pagesPerDay == n, Modifier.weight(1f)) { store.setPagesPerDay(n) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 60.dp).pressable { startOpen = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("بداية الحفظ", fontSize = 17.sp, fontWeight = FontWeight.Medium)
                        Text("صفحة ${state.startPage.ar()} • سورة ${quran.firstSurahOnPage(state.startPage).name}", color = Hx.T2, fontSize = 13.sp)
                    }
                    Icon(HIcons.Chevron, null, Modifier.size(20.dp), tint = Hx.T3)
                }
            }

            // ── شكل شريط التقدم ──
            SectionLabel("شكل شريط التقدم")
            FrostCard {
                val rows = ProgressStyle.names.indices.chunked(2)
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { i ->
                            val sel = state.progressStyle == i
                            val shape = RoundedCornerShape(16.dp)
                            Column(
                                Modifier
                                    .weight(1f)
                                    .height(132.dp)
                                    .pressable(role = Role.RadioButton, haptic = true) { store.setProgressStyle(i) }
                                    .clip(shape)
                                    .background(if (sel) p.accentSoft else Color.White.copy(alpha = 0.05f))
                                    .then(if (sel) Modifier.border(1.dp, p.accentLine, shape) else Modifier)
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    ProgressView(i, 0.62f, ringSize = 72.dp)
                                }
                                Text(ProgressStyle.names[i], color = if (sel) p.accent2 else Hx.Ivory, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }

            // ── الألوان ──
            SectionLabel("ألوان التطبيق")
            FrostCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    IslamicPalettes.all.forEach { pal ->
                        val sel = pal.id == state.paletteId
                        Column(
                            Modifier.width(76.dp).pressable(role = Role.RadioButton, haptic = true) { store.setPalette(pal.id) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier
                                    .size(54.dp)
                                    .border(if (sel) 2.dp else 1.dp, if (sel) pal.accent else Color.White.copy(alpha = 0.18f), CircleShape)
                                    .padding(5.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(pal.accent2, pal.accent, pal.orb2, pal.bg))),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (sel) Icon(HIcons.Check, null, Modifier.size(22.dp), tint = pal.accentInk)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(pal.nameAr, fontSize = 12.sp, textAlign = TextAlign.Center, color = if (sel) p.accent2 else Hx.T2, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // ── القراءة ──
            SectionLabel("القراءة")
            FrostCard {
                Text("وضع صفحة المصحف", fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadingModes.forEachIndexed { i, m ->
                        FilterPill(m.name, state.readingMode == i, Modifier.weight(1f)) { store.setReadingMode(i) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("حجم خط المصحف", Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.Medium)
                    IconCircle(HIcons.Minus, "تصغير") { store.setFontScale(state.fontScale - 0.05f) }
                    Text("${(state.fontScale * 100).roundToInt().ar()}٪", Modifier.width(60.dp), textAlign = TextAlign.Center, color = p.accent2, fontWeight = FontWeight.Bold)
                    IconCircle(HIcons.Plus, "تكبير") { store.setFontScale(state.fontScale + 0.05f) }
                }
            }

            // ── الودجت ──
            SectionLabel("ودجت الآيات المتجددة")
            FrostCard {
                Text("الودجت تعرض آية جديدة كل ربع ساعة من:", color = Hx.T2, fontSize = 15.sp)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill("آيات أثّرت فيّ", state.widgetSource == 0, Modifier.weight(1f)) { store.setWidgetSource(0) }
                    FilterPill("كل القرآن", state.widgetSource == 1, Modifier.weight(1f)) { store.setWidgetSource(1) }
                }
            }

            // ── التطبيق ──
            SectionLabel("التطبيق")
            UpdateCard()
            FrostCard(Modifier) {
                SettingsRow("ما الجديد", "مميزات الإصدار ${UpdateChecker.currentVersion.ar2()}", onWhatsNew)
                Box(Modifier.fillMaxWidth().height(1.dp).background(Hx.Sep))
                SettingsRow("عنّا", null) { aboutOpen = true }
            }
        }

        GlassSheet(startOpen, { startOpen = false }, title = "بداية الحفظ", tall = true) {
            Text("اختيار بداية جديدة بيبدأ خطة الحفظ من الأول.", color = Hx.T2, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            LazyColumn(Modifier.weight(1f)) {
                items(quran.surahs, key = { it.number }, contentType = { 0 }) { s ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 60.dp).pressable {
                            store.setStartPage(s.startPage); startOpen = false
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StarNumber(s.number.ar())
                        Spacer(Modifier.width(12.dp))
                        Text(s.name, Modifier.weight(1f), fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text("ص ${s.startPage.ar()}", color = Hx.T2, fontSize = 13.sp)
                    }
                }
            }
        }

        GlassSheet(aboutOpen, { aboutOpen = false }) {
            AboutContent { aboutOpen = false }
        }
    }
}

/** أرقام الإصدار بالعربي. */
fun String.ar2(): String = map { c -> if (c in '0'..'9') ('٠' + (c - '0')) else c }.joinToString("")

@Composable
private fun SettingsRow(title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).pressable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, color = Hx.T2, fontSize = 13.sp)
        }
        Icon(HIcons.Chevron, null, Modifier.size(20.dp), tint = Hx.T3)
    }
}

@Composable
private fun UpdateCard() {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<UpdateChecker.Result?>(null) }

    FrostCard {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).pressable(enabled = !checking) {
                checking = true
                scope.launch {
                    result = UpdateChecker.check()
                    checking = false
                }
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("البحث عن تحديث", fontSize = 17.sp, fontWeight = FontWeight.Medium)
                val sub = when (val r = result) {
                    null -> "الإصدار الحالي ${UpdateChecker.currentVersion.ar2()}"
                    is UpdateChecker.Result.UpToDate -> "أنت على أحدث إصدار (${r.current.ar2()})"
                    is UpdateChecker.Result.Available -> "في إصدار جديد: ${r.latest.ar2()}"
                    is UpdateChecker.Result.Failed -> r.reason
                }
                Text(sub, color = if (result is UpdateChecker.Result.Available) p.accent2 else Hx.T2, fontSize = 13.sp)
            }
            if (checking) CircularProgressIndicator(Modifier.size(22.dp), color = p.accent, strokeWidth = 2.dp)
            else Icon(HIcons.Undo, null, Modifier.size(20.dp), tint = Hx.T3)
        }
        val r = result
        if (r is UpdateChecker.Result.Available) {
            Spacer(Modifier.height(10.dp))
            PrimaryButton("تنزيل الإصدار ${r.latest.ar2()}", Modifier.fillMaxWidth()) { UpdateChecker.open(ctx, r.url) }
        }
    }
}

@Composable
fun AboutContent(onClose: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.size(76.dp).clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(p.accent2, p.accentDeep, p.orb2))),
            contentAlignment = Alignment.Center,
        ) { Icon(HIcons.Book, null, Modifier.size(38.dp), tint = p.accentInk) }
        Spacer(Modifier.height(14.dp))
        Text("حفظي", fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 28.sp)
        Text("الإصدار ${UpdateChecker.currentVersion.ar2()}", color = Hx.T2, fontSize = 13.sp)
        Spacer(Modifier.height(22.dp))
        Text("صنع بكل حب لوجه الله تعالى", fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 22.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text("أرجو منكم دعوة طيبة", color = p.accent2, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        GhostButton("تمام", Modifier.fillMaxWidth(), onClick = onClose)
    }
}

private class NewItem(val title: String, val body: String)

private val whatsNew = listOf(
    NewItem("أرقام الآيات اتظبطت", "رقم الآية بقى جزء من السطر ﴿١﴾ ومبقاش يغطي الكلام، والرسم العثماني والتشكيل زي ما هم."),
    NewItem("٤ لوحات ألوان إسلامية", "ذهب نور، زمرد المدينة، فيروز أصفهان، ياقوت قرطبة — من المزيد."),
    NewItem("البحث عن تحديث", "زرار في المزيد بيدور على آخر إصدار وينزّله لك."),
    NewItem("عنّا", "صنع بكل حب لوجه الله تعالى."),
    NewItem("٤ أشكال لشريط التقدم", "كبسولة، حلقة، مقاطع، قوس — اختار اللي يريحك."),
    NewItem("آيات أثّرت فيّ", "اضغط على أي آية في المصحف أو ضيفها يدوي، ومعاها ملاحظتك والتفسير."),
    NewItem("٤ ودجت زجاجية", "آية متجددة كل ربع ساعة، التقدم الكلي، ورد النهاردة، وآية اليوم."),
)

@Composable
fun WhatsNewContent(onClose: () -> Unit) {
    val p = LocalPalette.current
    Text("الجديد في حفظي", fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 28.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    Text("الإصدار ${UpdateChecker.currentVersion.ar2()}", color = Hx.T2, fontSize = 13.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    Spacer(Modifier.height(18.dp))
    whatsNew.forEach { item ->
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(p.accentSoft), contentAlignment = Alignment.Center) {
                Icon(HIcons.Sparkle, null, Modifier.size(20.dp), tint = p.accent2)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(item.body, color = Hx.T2, fontSize = 14.sp, lineHeight = 21.sp)
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    PrimaryButton("يلا نبدأ", Modifier.fillMaxWidth(), onClick = onClose)
}
