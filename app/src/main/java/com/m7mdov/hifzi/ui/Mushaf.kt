package com.m7mdov.hifzi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.m7mdov.hifzi.data.*

private var familyCache: FontFamily? = null
@Composable
fun quranFamily(): FontFamily {
    val ctx = LocalContext.current
    return familyCache ?: FontFamily(androidx.compose.ui.text.font.Typeface(Quran.quranFont(ctx))).also { familyCache = it }
}
const val BASMALA = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"

/** وضع الصفحة: قراءة عادية، أو ورد (المطلوب واضح والباقي باهت + إخفاء للاختبار) */
@Immutable data class PageMode(val targets: Set<AyahRef> = emptySet(), val hideTargets: Boolean = false) {
    val isWird get() = targets.isNotEmpty()
}

/** تكبير الخط بإصبعين: بيبلّغ بالنسبة لحظيًا، والحجم بيتثبّت لما تشيل صوابعك */
fun Modifier.pinchZoom(onZoom: (Float) -> Unit, onEnd: () -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var z = 1f; var zooming = false
        do {
            val e = awaitPointerEvent()
            if (e.changes.count { it.pressed } >= 2) {
                z *= e.calculateZoom(); zooming = true; onZoom(z)
                e.changes.forEach { it.consume() }
            }
        } while (e.changes.any { it.pressed })
        if (zooming) onEnd()
    }
}

/** صفحة المصحف: ورقة معتمة (أبيض/كريمي/أسود) بإطار مزخرف بسيط، والنص بالرسم العثماني وأرقام الآيات في دواير خضرا */
@Composable
fun MushafPage(page: Int, paper: Paper, favKeys: Set<AyahRef>, fontSize: Int, mode: PageMode, modifier: Modifier = Modifier, onAyahTap: (AyahRef) -> Unit) {
    val p = LocalPalette.current
    val segments = remember(page) { Quran.segments(page) }
    Column(
        modifier.background(paper.bg, RoundedCornerShape(18.dp)).drawBehind {
            val a = 5.dp.toPx(); val b = 9.dp.toPx(); val r = CornerRadius(14.dp.toPx())
            drawRoundRect(paper.frame, Offset(a, a), Size(size.width - 2 * a, size.height - 2 * a), r, style = Stroke(2.dp.toPx()))
            drawRoundRect(paper.frame.copy(alpha = .6f), Offset(b, b), Size(size.width - 2 * b, size.height - 2 * b), r, style = Stroke(.8.dp.toPx()))
        }.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        if (segments.isEmpty()) return@Column
        Row(Modifier.fillMaxWidth()) {
            Text("سورة ${Quran.surah(segments.last().surah).name}", style = T.caption, color = paper.ink.copy(alpha = .55f), modifier = Modifier.weight(1f))
            Text("الجزء ${Quran.juzOfPage(page).ar()}", style = T.caption, color = paper.ink.copy(alpha = .55f))
        }
        Spacer(Modifier.height(6.dp))
        segments.forEach { seg ->
            if (seg.fromAyah == 1) {
                SurahBanner(seg.surah, paper)
                if (seg.surah != 1 && seg.surah != 9)
                    Text(BASMALA, Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        style = TextStyle(fontFamily = quranFamily(), fontSize = fontSize.sp, color = paper.ink, textAlign = TextAlign.Center))
            }
            SegmentText(seg, paper, favKeys, fontSize, mode, onAyahTap)
        }
        Spacer(Modifier.height(8.dp))
        Text(page.ar(), style = T.footnote, color = paper.ink.copy(alpha = .55f), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun SurahBanner(s: Int, paper: Paper) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).border(1.5.dp, paper.frame, RoundedCornerShape(12.dp))
        .background(paper.frame.copy(alpha = .22f), RoundedCornerShape(12.dp)).padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Text("سورة ${Quran.surah(s).name}", style = TextStyle(fontFamily = quranFamily(), fontSize = 22.sp, color = if (paper.bg.luminance() < .3f) p.title else Color(0xFF7A5A16)))
    }
}

private fun Color.luminance(): Float = .2126f * red + .7152f * green + .0722f * blue

@Immutable private data class Span(val start: Int, val end: Int, val ref: AyahRef)

@Composable
private fun SegmentText(seg: PageSegment, paper: Paper, favKeys: Set<AyahRef>, fontSize: Int, mode: PageMode, onTap: (AyahRef) -> Unit) {
    val p = LocalPalette.current
    val fam = quranFamily()
    val dim = paper.ink.copy(alpha = .38f)
    val hidden = paper.ink.copy(alpha = .06f)
    val built = remember(seg, favKeys, mode, paper) {
        val spans = ArrayList<Span>()
        val s = buildAnnotatedString {
            for (a in seg.fromAyah..seg.toAyah) {
                val r = AyahRef(seg.surah, a); val st = length
                val target = r in mode.targets
                val color = when { !mode.isWird -> paper.ink; target && mode.hideTargets -> hidden; target -> paper.ink; else -> dim }
                withStyle(SpanStyle(color = color, background = when { r in favKeys -> p.accentSoft.copy(alpha = .45f); mode.isWird && target && !mode.hideTargets -> p.wird; else -> Color.Unspecified })) {
                    append(Quran.text(r))
                }
                append(" "); appendInlineContent("n$a", a.toString()); append(" ")
                spans += Span(st, length, r)
            }
        }
        s to spans
    }
    val (text, spans) = built
    val inline = remember(seg, fontSize) {
        (seg.fromAyah..seg.toAyah).associate { a ->
            "n$a" to InlineTextContent(Placeholder(1.35.em, 1.35.em, PlaceholderVerticalAlign.TextCenter)) { AyahNumber(a, fontSize) }
        }
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text, inlineContent = inline, onTextLayout = { layout = it },
        modifier = Modifier.fillMaxWidth().pointerInput(spans) {
            detectTapGestures { pos -> layout?.let { l -> val o = l.getOffsetForPosition(pos); spans.firstOrNull { o >= it.start && o < it.end }?.let { onTap(it.ref) } } }
        },
        style = TextStyle(fontFamily = fam, fontSize = fontSize.sp, lineHeight = (fontSize * 1.95f).sp, textAlign = TextAlign.Justify, textDirection = TextDirection.Rtl)
    )
}

/** رقم الآية في دايرة خضرا (زي المصاحف المطبوعة في التطبيقات) */
@Composable
fun AyahNumber(n: Int, fontSize: Int) {
    Box(Modifier.fillMaxSize().padding(1.dp).background(Color(0xFFCFE3B4), CircleShape).border(1.dp, Color(0xFF5E8B35), CircleShape),
        contentAlignment = Alignment.Center) {
        Text(n.ar(), style = TextStyle(fontSize = (fontSize * .46f).sp, lineHeight = (fontSize * .5f).sp, color = Color(0xFF2F4A17), textAlign = TextAlign.Center))
    }
}
