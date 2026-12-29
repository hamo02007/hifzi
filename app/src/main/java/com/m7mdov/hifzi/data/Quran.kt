package com.m7mdov.hifzi.data

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Immutable
data class Ayah(
    val index: Int,
    val surah: Int,
    val number: Int,
    val page: Int,
    val juz: Int,
    val text: String,
) {
    val key: Long get() = surah * 1000L + number
}

@Immutable
data class Surah(
    val number: Int,
    val name: String,
    val ayahCount: Int,
    val meccan: Boolean,
    val startPage: Int,
)

@Immutable
class QuranData internal constructor(
    val ayat: List<Ayah>,
    val surahs: List<Surah>,
    private val pageStart: IntArray,
    private val surahStart: IntArray,
) {
    val pageCount: Int get() = pageStart.size - 2

    fun ayatOfPage(page: Int): List<Ayah> {
        val p = page.coerceIn(1, pageCount)
        return ayat.subList(pageStart[p], pageStart[p + 1])
    }

    fun surah(number: Int): Surah = surahs[(number - 1).coerceIn(0, surahs.lastIndex)]

    fun ayah(surah: Int, number: Int): Ayah? {
        if (surah !in 1..surahs.size) return null
        val s = surahs[surah - 1]
        if (number !in 1..s.ayahCount) return null
        return ayat[surahStart[surah - 1] + number - 1]
    }

    fun firstSurahOnPage(page: Int): Surah = surah(ayatOfPage(page).first().surah)

    fun juzOfPage(page: Int): Int = ayatOfPage(page).first().juz

    fun surahNamesBetween(from: Int, to: Int): String {
        val names = LinkedHashSet<String>()
        for (p in from.coerceIn(1, pageCount)..to.coerceIn(1, pageCount)) {
            ayatOfPage(p).forEach { names.add(surah(it.surah).name) }
        }
        return names.joinToString("، ")
    }

    val basmala: String get() = ayat[0].text

    fun ayahOfDay(epochDay: Long = LocalDate.now().toEpochDay()): Ayah =
        ayat[Math.floorMod(epochDay * 2654435761L + 7919L, ayat.size.toLong()).toInt()]

    fun ayahForSlot(slot: Long): Ayah =
        ayat[Math.floorMod(slot * 40503L + 977L, ayat.size.toLong()).toInt()]
}

object QuranRepository {
    @Volatile
    private var cache: QuranData? = null

    fun loadSync(context: Context): QuranData {
        cache?.let { return it }
        synchronized(this) {
            cache?.let { return it }
            val data = parse(context.applicationContext)
            cache = data
            return data
        }
    }

    suspend fun load(context: Context): QuranData = withContext(Dispatchers.IO) { loadSync(context) }

    private fun parse(ctx: Context): QuranData {
        val ayat = ArrayList<Ayah>(6236)
        ctx.assets.open("quran/quran.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { line ->
                if (line.isBlank()) return@forEach
                val p = line.split('\t', limit = 5)
                if (p.size < 5) return@forEach
                ayat.add(Ayah(ayat.size, p[0].toInt(), p[1].toInt(), p[2].toInt(), p[3].toInt(), p[4]))
            }
        }
        check(ayat.size >= 6236) { "quran data incomplete" }

        val maxPage = ayat.maxOf { it.page }
        val pageStart = IntArray(maxPage + 2) { -1 }
        for (a in ayat) if (pageStart[a.page] == -1) pageStart[a.page] = a.index
        pageStart[maxPage + 1] = ayat.size
        for (p in maxPage downTo 1) if (pageStart[p] == -1) pageStart[p] = pageStart[p + 1]
        pageStart[0] = 0

        val surahStart = IntArray(114) { -1 }
        val counts = IntArray(114)
        for (a in ayat) {
            if (surahStart[a.surah - 1] == -1) surahStart[a.surah - 1] = a.index
            counts[a.surah - 1]++
        }

        val names = HashMap<Int, Pair<String, Boolean>>()
        ctx.assets.open("quran/surahs.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { line ->
                val p = line.split('\t')
                if (p.size >= 2) {
                    val meccan = p.getOrNull(3)?.contains("Mecc", ignoreCase = true) ?: true
                    names[p[0].toInt()] = p[1] to meccan
                }
            }
        }
        val surahs = (1..114).map { n ->
            val (name, meccan) = names[n] ?: ("$n" to true)
            Surah(n, name, counts[n - 1], meccan, ayat[surahStart[n - 1]].page)
        }
        return QuranData(ayat, surahs, pageStart, surahStart)
    }
}

object Tafsir {
    const val NONE = 0
    const val MUYASSAR = 1
    const val IBN_KATHIR = 2

    fun label(source: Int): String = when (source) {
        MUYASSAR -> "التفسير الميسر"
        IBN_KATHIR -> "تفسير ابن كثير"
        else -> "بدون تفسير"
    }

    @Volatile
    private var muyassar: HashMap<Long, String>? = null
    private val ibnKathir = object : LinkedHashMap<Int, Map<Int, String>>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Map<Int, String>>?): Boolean = size > 3
    }
    @Volatile
    private var hasIk: Boolean? = null

    fun hasIbnKathir(ctx: Context): Boolean = hasIk ?: runCatching {
        ctx.assets.list("tafsir_ik")?.isNotEmpty() == true
    }.getOrDefault(false).also { hasIk = it }

    /** يُستدعى من خيط خلفي فقط. */
    fun get(ctx: Context, source: Int, surah: Int, ayah: Int): String? = when (source) {
        MUYASSAR -> muyassar(ctx)[surah * 1000L + ayah]
        IBN_KATHIR -> ibnKathir(ctx, surah)[ayah]
        else -> null
    }

    private fun muyassar(ctx: Context): Map<Long, String> {
        muyassar?.let { return it }
        synchronized(this) {
            muyassar?.let { return it }
            val map = HashMap<Long, String>(6400)
            runCatching {
                ctx.assets.open("tafsir/muyassar.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                    lines.forEach { line ->
                        val p = line.split('\t', limit = 3)
                        if (p.size == 3) map[p[0].toInt() * 1000L + p[1].toInt()] = p[2].replace("\\n", "\n")
                    }
                }
            }
            muyassar = map
            return map
        }
    }

    @Synchronized
    private fun ibnKathir(ctx: Context, surah: Int): Map<Int, String> = ibnKathir.getOrPut(surah) {
        runCatching<Map<Int, String>> {
            val map = HashMap<Int, String>()
            ctx.assets.open("tafsir_ik/%03d.tsv".format(surah)).bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line ->
                    val p = line.split('\t', limit = 2)
                    if (p.size == 2) map[p[0].toInt()] = p[1].replace("\\n", "\n")
                }
            }
            map
        }.getOrDefault(emptyMap())
    }
}

private val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

fun Int.ar(): String {
    val s = toString()
    val sb = StringBuilder(s.length)
    for (c in s) sb.append(if (c in '0'..'9') arabicDigits[c - '0'] else c)
    return sb.toString()
}
