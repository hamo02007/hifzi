package com.m7mdov.hifzi.data

import android.content.Context
import android.graphics.Typeface
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Surah(
    val n: Int, val name: String, val ayahs: Int, val page: Int,
    val planIndex: Int, val pages: Double
)

data class AyahRef(val surah: Int, val ayah: Int) {
    fun key() = "$surah:$ayah"
    companion object {
        fun parse(k: String): AyahRef? = k.split(":").takeIf { it.size == 2 }?.let {
            val s = it[0].toIntOrNull(); val a = it[1].toIntOrNull()
            if (s != null && a != null) AyahRef(s, a) else null
        }
    }
}

/** مستودع القرآن: كل البيانات من assets (أوفلاين بالكامل). */
object Quran {
    lateinit var surahs: List<Surah>; private set
    lateinit var planOrder: List<Int>; private set
    var mushafPages = 569; private set
    private var text: List<List<String>>? = null
    private val tafsirCache = HashMap<String, List<String>>()
    private var font: Typeface? = null
    @Volatile private var ready = false

    @Synchronized
    fun init(ctx: Context) {
        if (ready) return
        val js = JSONObject(ctx.assets.open("meta/surahs.json").bufferedReader().use { it.readText() })
        val arr = js.getJSONArray("surahs")
        surahs = (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Surah(o.getInt("n"), o.getString("name"), o.getInt("ayahs"), o.getInt("page"),
                o.getInt("plan"), o.getDouble("pages"))
        }
        val ord = js.getJSONArray("order")
        planOrder = (0 until ord.length()).map { ord.getInt(it) }
        mushafPages = js.optInt("totalPages", 569)
        ready = true
    }

    fun surah(n: Int) = surahs[n - 1]

    @Synchronized
    fun allText(ctx: Context): List<List<String>> {
        text?.let { return it }
        val t = try {
            val a = JSONArray(ctx.assets.open("quran/quran.json").bufferedReader().use { it.readText() })
            (0 until a.length()).map { i ->
                val s = a.getJSONArray(i); (0 until s.length()).map { s.getString(it) }
            }
        } catch (e: Exception) {
            surahs.map { s -> List(s.ayahs) { "" } }
        }
        text = t
        return t
    }

    fun ayah(ctx: Context, r: AyahRef): String =
        allText(ctx).getOrNull(r.surah - 1)?.getOrNull(r.ayah - 1) ?: ""

    /** تفسير: source = "ibnkathir" أو "muyassar" */
    fun tafsir(ctx: Context, source: String, r: AyahRef): String {
        val key = "$source/${r.surah}"
        val list = synchronized(tafsirCache) {
            tafsirCache.getOrPut(key) {
                try {
                    val a = JSONArray(ctx.assets.open("tafsir/$source/${r.surah}.json").bufferedReader().use { it.readText() })
                    (0 until a.length()).map { a.getString(it) }
                } catch (e: Exception) { emptyList() }
            }
        }
        var t = list.getOrNull(r.ayah - 1).orEmpty()
        // ابن كثير بيفسّر أحيانًا مجموعة آيات مرة واحدة: نرجع لأقرب آية قبلها فيها تفسير
        if (t.isBlank() && source == "ibnkathir") {
            var i = r.ayah - 2
            while (i >= 0 && t.isBlank()) { t = list.getOrNull(i).orEmpty(); i-- }
            if (t.isNotBlank()) t = "(تفسير مشترك مع آيات قبلها)\n\n$t"
        }
        return t
    }

    fun quranFont(ctx: Context): Typeface {
        font?.let { return it }
        val f = try { Typeface.createFromAsset(ctx.assets, "fonts/quran.ttf") } catch (e: Exception) { Typeface.SERIF }
        font = f
        return f
    }

    fun randomAyah(seed: Long? = null): AyahRef {
        val rnd = if (seed != null) java.util.Random(seed) else java.util.Random()
        var k = rnd.nextInt(6236)
        for (s in surahs) { if (k < s.ayahs) return AyahRef(s.n, k + 1); k -= s.ayahs }
        return AyahRef(1, 1)
    }

    /** نسخ ملف المصحف لمجلد التطبيق (PdfRenderer محتاج ملف حقيقي) */
    fun mushafFile(ctx: Context): File {
        val f = File(ctx.filesDir, "mushaf.pdf")
        if (!f.exists() || f.length() == 0L) {
            ctx.assets.open("mushaf.pdf").use { i -> f.outputStream().use { o -> i.copyTo(o) } }
        }
        return f
    }

    /** السورة اللي بتبدأ في صفحة المصحف دي أو قبلها */
    fun surahsOnPage(page: Int): List<Surah> {
        val starting = surahs.filter { it.page == page }
        val before = surahs.lastOrNull { it.page < page }
        return (listOfNotNull(before) + starting).distinct()
    }
}

private val AR = charArrayOf('٠','١','٢','٣','٤','٥','٦','٧','٨','٩')
fun Int.ar(): String = toString().map { if (it in '0'..'9') AR[it - '0'] else it }.joinToString("")
fun String.arDigits(): String = map { if (it in '0'..'9') AR[it - '0'] else it }.joinToString("")
