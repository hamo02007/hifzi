package com.m7mdov.hifzi.data

import android.content.Context
import android.graphics.Typeface
import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

@Immutable data class Surah(val n: Int, val name: String, val ayahs: Int, val pages: Double)

@Immutable data class AyahRef(val surah: Int, val ayah: Int) {
    fun key() = "$surah:$ayah"
    companion object {
        fun parse(k: String): AyahRef? {
            val i = k.indexOf(':'); if (i <= 0) return null
            val s = k.substring(0, i).toIntOrNull() ?: return null
            val a = k.substring(i + 1).toIntOrNull() ?: return null
            return if (s in 1..114 && a >= 1) AyahRef(s, a) else null
        }
    }
}

@Immutable data class PageSegment(val surah: Int, val fromAyah: Int, val toAyah: Int)

/** بيانات المصحف كلها في الذاكرة كمصفوفات بسيطة (خفيفة وسريعة على الأجهزة الضعيفة) */
object Quran {
    const val PAGES = 604
    const val AYAHS = 6236
    var surahs: List<Surah> = emptyList(); private set
    var planOrder: List<Int> = emptyList(); private set
    private var off = IntArray(115)
    private var lines: Array<String> = emptyArray()
    private var pageStart = IntArray(PAGES + 1)
    private var pageJuz = IntArray(PAGES)
    private var pageOfG = IntArray(AYAHS)
    private var weightG = FloatArray(AYAHS)
    private var surahPage = IntArray(115)
    val juzStart = IntArray(31)
    @Volatile var loaded = false; private set
    @Volatile private var font: Typeface? = null
    private val cache = android.util.LruCache<String, List<String>>(6)

    @Synchronized fun load(ctx: Context) {
        if (loaded) return
        val am = ctx.assets
        val js = runCatching { JSONObject(am.open("meta/surahs.json").bufferedReader().use { it.readText() }) }.getOrNull()
        if (js == null) { surahs = List(114) { Surah(it + 1, "${it + 1}", 1, 1.0) }; planOrder = (114 downTo 1).toList(); loaded = true; return }
        val arr = js.getJSONArray("surahs")
        surahs = List(arr.length()) { val o = arr.getJSONObject(it); Surah(o.getInt("n"), o.getString("name"), o.getInt("ayahs"), o.getDouble("pages")) }
        val ord = js.getJSONArray("order"); planOrder = List(ord.length()) { ord.getInt(it) }
        off = IntArray(115); for (i in 0 until 114) off[i + 1] = off[i] + surahs[i].ayahs
        val l = am.open("quran/quran.txt").bufferedReader(Charsets.UTF_8).use { it.readLines() }
        lines = Array(AYAHS) { l.getOrElse(it) { "" } }
        val pj = JSONObject(am.open("quran/pages.json").bufferedReader().use { it.readText() })
        val s = pj.getJSONArray("start"); val j = pj.getJSONArray("juz")
        for (i in 0 until PAGES) { pageStart[i] = s.getInt(i); pageJuz[i] = j.getInt(i) }
        pageStart[PAGES] = AYAHS
        for (p in 0 until PAGES) {
            var t = 0
            for (g in pageStart[p] until pageStart[p + 1]) { pageOfG[g] = p + 1; t += lines[g].length.coerceAtLeast(1) }
            for (g in pageStart[p] until pageStart[p + 1]) weightG[g] = lines[g].length.coerceAtLeast(1).toFloat() / t.coerceAtLeast(1)
        }
        for (n in 1..114) surahPage[n] = pageOfG[off[n - 1]]
        for (p in PAGES downTo 1) juzStart[pageJuz[p - 1]] = p
        loaded = true
    }

    val hasText get() = loaded && lines.isNotEmpty() && lines[0].isNotEmpty()
    fun surah(n: Int) = surahs[(n - 1).coerceIn(0, surahs.size - 1)]
    fun global(r: AyahRef) = off[r.surah - 1] + r.ayah - 1
    fun refOf(g: Int): AyahRef { var s = 1; while (s < 114 && off[s] <= g) s++; return AyahRef(s, g - off[s - 1] + 1) }
    fun text(r: AyahRef) = lines.getOrElse(global(r)) { "" }
    fun pageOf(r: AyahRef) = if (hasText) pageOfG[global(r)] else 1
    fun weight(r: AyahRef) = if (hasText) weightG[global(r)] else 0.05f
    fun juzOfPage(p: Int) = pageJuz[(p - 1).coerceIn(0, PAGES - 1)]
    fun surahStartPage(s: Int) = surahPage[s].coerceAtLeast(1)
    fun firstSurahOnPage(p: Int) = refOf(pageStart[p - 1]).surah
    fun randomAyah(seed: Long) = refOf(java.util.Random(seed).nextInt(AYAHS))

    fun segments(page: Int): List<PageSegment> {
        if (!hasText) return emptyList()
        val out = ArrayList<PageSegment>(3)
        var g = pageStart[page - 1]; val end = pageStart[page]
        while (g < end) {
            val r = refOf(g); val segEnd = minOf(end - 1, off[r.surah] - 1)
            out += PageSegment(r.surah, r.ayah, r.ayah + (segEnd - g)); g = segEnd + 1
        }
        return out
    }

    /** ابن كثير بيفسّر مجموعة آيات مرة واحدة: لو الآية فاضية نرجع لأقرب آية قبلها فيها تفسير */
    fun tafsir(ctx: Context, src: String, r: AyahRef): String {
        val key = "$src/${r.surah}"
        val list = cache.get(key) ?: runCatching {
            val a = JSONArray(ctx.assets.open("tafsir/$src/${r.surah}.json").bufferedReader().use { it.readText() })
            List(a.length()) { a.optString(it) }
        }.getOrDefault(emptyList()).also { cache.put(key, it) }
        var i = r.ayah - 1
        while (i >= 0 && list.getOrNull(i).isNullOrBlank()) i--
        return if (i < 0) "" else (if (i != r.ayah - 1) "(تفسير الآيات من ${(i + 1).ar()})\n\n" else "") + list[i]
    }

    fun quranFont(ctx: Context): Typeface = font ?: synchronized(this) {
        font ?: runCatching { Typeface.createFromAsset(ctx.assets, "fonts/quran.ttf") }.getOrDefault(Typeface.SERIF).also { font = it }
    }
}

private val AR = "٠١٢٣٤٥٦٧٨٩"
fun Int.ar(): String = toString().arDigits()
fun String.arDigits(): String { val b = StringBuilder(length); for (c in this) b.append(if (c in '0'..'9') AR[c - '0'] else c); return b.toString() }
val JUZ_NAMES = listOf("الأول","الثاني","الثالث","الرابع","الخامس","السادس","السابع","الثامن","التاسع","العاشر",
    "الحادي عشر","الثاني عشر","الثالث عشر","الرابع عشر","الخامس عشر","السادس عشر","السابع عشر","الثامن عشر","التاسع عشر","العشرون",
    "الحادي والعشرون","الثاني والعشرون","الثالث والعشرون","الرابع والعشرون","الخامس والعشرون","السادس والعشرون","السابع والعشرون","الثامن والعشرون","التاسع والعشرون","الثلاثون")
