package com.m7mdov.hifzi.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.m7mdov.hifzi.ui.theme.LocalPalette
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val arLocale: Locale = Locale.forLanguageTag("ar-EG")

@Composable
fun HomeScreen(
    quran: QuranData,
    state: AppState,
    store: AppStore,
    onOpenPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val dateLine = remember(state.day) {
        runCatching {
            HijrahDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM y", arLocale))
        }.getOrElse { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", arLocale)) }
    }
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 18.dp, bottom = 170.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LargeTitle(dateLine, "الورد اليومي")
        Spacer(Modifier.height(4.dp))

        // ── ورد النهاردة ──
        FrostCard {
            val round = ProgressStyle.isRound(state.progressStyle)
            val rangeText = if (state.todayTo > state.todayFrom) "صفحة ${state.todayFrom.ar()} إلى ${state.todayTo.ar()}" else "صفحة ${state.todayFrom.ar()}"
            val surahs = remember(state.todayFrom, state.todayTo) { quran.surahNamesBetween(state.todayFrom, state.todayTo) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("وردك النهاردة", fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    Spacer(Modifier.height(4.dp))
                    if (state.finished) {
                        Text("أتممت حفظ الخطة، ما شاء الله", color = p.accent2, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Text(rangeText, color = Hx.Ivory, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                        Text(surahs, color = Hx.T2, fontSize = 15.sp)
                    }
                }
                if (round) {
                    ProgressView(state.progressStyle, state.todayProgress, ringSize = 110.dp) {
                        Text("${state.doneToday.ar()}/${state.pagesPerDay.ar()}", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            if (!round) {
                Spacer(Modifier.height(14.dp))
                ProgressView(state.progressStyle, state.todayProgress)
            }
            Spacer(Modifier.height(12.dp))
            val status = when {
                state.finished -> "تقدر تراجع وتثبّت اللي حفظته"
                state.todayComplete && state.doneToday > state.pagesPerDay -> "سبّقت ${(state.doneToday - state.pagesPerDay).ar()} صفحة زيادة، ربنا يبارك"
                state.todayComplete -> "خلّصت وردك، تقدر تسبّق لو حابب"
                else -> "فاضلك ${(state.pagesPerDay - state.doneToday).ar()} صفحة • الصفحة الحالية ${state.nextPage.ar()}"
            }
            Text(status, color = Hx.T2, fontSize = 14.sp)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PrimaryButton(
                    text = if (state.todayComplete) "سبّق صفحة" else "حفظت الصفحة",
                    modifier = Modifier.weight(1f),
                    enabled = !state.finished,
                    icon = HIcons.Check,
                ) { store.memorizePage() }
                GhostButton("افتح", icon = HIcons.Book) { onOpenPage(state.nextPage) }
                IconCircle(HIcons.Undo, "تراجع عن آخر صفحة") { store.undoPage() }
            }
        }

        // ── التقدم الكلي ──
        FrostCard {
            Text("التقدم الكلي في الحفظ", fontFamily = Fonts.Amiri, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(Modifier.height(12.dp))
            val percent = (state.totalProgress * 100f).roundToInt()
            if (ProgressStyle.isRound(state.progressStyle)) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ProgressView(state.progressStyle, state.totalProgress, ringSize = 176.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${percent.ar()}٪", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = p.accent2)
                            Text("${state.memorized.ar()} من ${state.totalPages.ar()}", fontSize = 12.sp, color = Hx.T2)
                        }
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${percent.ar()}٪", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = p.accent2)
                    Spacer(Modifier.width(10.dp))
                    Text("${state.memorized.ar()} من ${state.totalPages.ar()} صفحة", color = Hx.T2, fontSize = 15.sp, modifier = Modifier.padding(bottom = 6.dp))
                }
                Spacer(Modifier.height(10.dp))
                ProgressView(state.progressStyle, state.totalProgress)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "أنت الآن في الجزء ${quran.juzOfPage(state.nextPage).ar()} • ${quran.firstSurahOnPage(state.nextPage).name}",
                color = Hx.T2, fontSize = 14.sp,
            )
        }

        // ── آية اليوم ──
        val ayah = remember(state.day) { quran.ayahOfDay() }
        val surah = quran.surah(ayah.surah)
        FrostCard {
            Text("آية اليوم", color = p.accent2, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            AyahText(
                listOf(ayah), textColor = Hx.Ivory, markerColor = p.accent2,
                fontSize = 23.sp, lineHeightFactor = 2.0f, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StarNumber(surah.number.ar())
                Spacer(Modifier.width(8.dp))
                Text("سورة ${surah.name} • الآية ${ayah.number.ar()}", Modifier.weight(1f), color = Hx.T2, fontSize = 14.sp)
                GhostButton("افتحها") { onOpenPage(ayah.page) }
            }
        }
    }
}
