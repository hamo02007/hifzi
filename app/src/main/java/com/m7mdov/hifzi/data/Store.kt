package com.m7mdov.hifzi.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Favorite(val ref: AyahRef, val note: String, val date: Long)

data class TodayTask(
    val ayahs: List<AyahRef>,   // ورد النهاردة
    val target: Int,            // عدد آيات الورد
    val done: Int               // اللي اتحفظ النهاردة (ممكن يزيد عن الورد لو سبقت)
)

/** كل بيانات المستخدم محفوظة محليًا في SharedPreferences (متاحة للتطبيق والودجت). */
object Store {
    private lateinit var p: SharedPreferences
    /** أي تغيير بيزوّد الرقم دا عشان الواجهة تتحدث */
    val version = mutableIntStateOf(0)
    var onChanged: ((Context) -> Unit)? = null
    private var appCtx: Context? = null

    fun init(ctx: Context) {
        if (::p.isInitialized) return
        appCtx = ctx.applicationContext
        p = ctx.applicationContext.getSharedPreferences("hifzi", Context.MODE_PRIVATE)
        Quran.init(ctx)
    }

    private fun changed() {
        version.intValue++
        appCtx?.let { onChanged?.invoke(it) }
    }

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    // ---------------- الحفظ ----------------
    fun memorized(s: Int): Int = p.getInt("m_$s", 0)

    private fun setMemorized(s: Int, v: Int) {
        val su = Quran.surah(s)
        val nv = v.coerceIn(0, su.ayahs)
        val e = p.edit().putInt("m_$s", nv)
        if (nv == su.ayahs && p.getLong("done_$s", 0L) == 0L) e.putLong("done_$s", System.currentTimeMillis())
        if (nv < su.ayahs) e.remove("done_$s")
        e.apply()
    }

    fun completedAt(s: Int): Long = p.getLong("done_$s", 0L)

    fun isMemorized(r: AyahRef) = memorized(r.surah) >= r.ayah

    /** تسجيل آية إنها اتحفظت (وكل اللي قبلها في نفس السورة) */
    fun markMemorized(r: AyahRef) {
        val before = memorized(r.surah)
        if (r.ayah <= before) return
        setMemorized(r.surah, r.ayah)
        addDone(r.ayah - before)
        changed()
    }

    fun unmark(r: AyahRef) {
        val before = memorized(r.surah)
        if (r.ayah > before) return
        setMemorized(r.surah, r.ayah - 1)
        addDone(-(before - (r.ayah - 1)))
        changed()
    }

    fun setSurahFull(s: Int, full: Boolean) {
        val before = memorized(s)
        val target = if (full) Quran.surah(s).ayahs else 0
        setMemorized(s, target)
        addDone(target - before)
        changed()
    }

    private fun addDone(d: Int) {
        val k = "day_" + today()
        p.edit().putInt(k, (p.getInt(k, 0) + d).coerceAtLeast(0)).apply()
    }

    fun doneOn(day: String) = p.getInt("day_$day", 0)

    fun review(s: Int, which: Int) = p.getBoolean("r${which}_$s", false)
    fun setReview(s: Int, which: Int, v: Boolean) { p.edit().putBoolean("r${which}_$s", v).apply(); changed() }

    /** أول آية مش محفوظة حسب ترتيب الخطة (من الأقصر للأطول) */
    fun cursor(): AyahRef? {
        for (n in Quran.planOrder) {
            val m = memorized(n)
            if (m < Quran.surah(n).ayahs) return AyahRef(n, m + 1)
        }
        return null
    }

    fun totalAyahsMemorized() = Quran.surahs.sumOf { memorized(it.n) }

    /** التقدم الكلي بالأوجه زي ملف الخطة (إجمالي ٥٩٣٫٦٥ وجه) */
    fun overallFraction(): Float {
        var done = 0.0; var total = 0.0
        for (s in Quran.surahs) { total += s.pages; done += s.pages * memorized(s.n) / s.ayahs }
        return if (total == 0.0) 0f else (done / total).toFloat()
    }

    fun completedSurahs() = Quran.surahs.count { memorized(it.n) >= it.ayahs }

    // ---------------- الورد اليومي ----------------
    /** وحدة الورد: "ayah" أو "page" */
    var quotaUnit: String
        get() = p.getString("q_unit", "ayah")!!
        set(v) { p.edit().putString("q_unit", v).remove("task_day").apply(); changed() }
    /** عدد الآيات أو عدد الأوجه ×٤ (يعني ١ = ربع وجه) */
    var quotaValue: Int
        get() = p.getInt("q_val", 5)
        set(v) { p.edit().putInt("q_val", v.coerceAtLeast(1)).remove("task_day").apply(); changed() }

    fun quotaLabel(): String = if (quotaUnit == "ayah") "${quotaValue.ar()} آيات يوميًا" else when (quotaValue) {
        1 -> "ربع وجه يوميًا"; 2 -> "نصف وجه يوميًا"; 3 -> "ثلاثة أرباع وجه يوميًا"
        4 -> "وجه يوميًا"; else -> "${(quotaValue / 4.0).toString().arDigits()} وجه يوميًا"
    }

    /** يحسب ورد اليوم مرة واحدة في بداية اليوم ويثبّته */
    fun todayTask(): TodayTask {
        val day = today()
        val saved = if (p.getString("task_day", "") == day) p.getString("task_list", "") else null
        val list: List<AyahRef> = if (!saved.isNullOrEmpty()) {
            saved.split(",").mapNotNull { AyahRef.parse(it) }
        } else {
            val l = nextAyahs(cursor(), quota())
            p.edit().putString("task_day", day).putString("task_list", l.joinToString(",") { it.key() }).apply()
            l
        }
        return TodayTask(list, list.size, doneOn(day))
    }

    private fun quota(): Double = if (quotaUnit == "ayah") quotaValue.toDouble() else quotaValue / 4.0

    /** الآيات التالية من موضع معيّن بقدر الحصة (آيات أو أوجه) */
    fun nextAyahs(from: AyahRef?, amount: Double): List<AyahRef> {
        if (from == null) return emptyList()
        val out = ArrayList<AyahRef>()
        var acc = 0.0
        var started = false
        for (n in Quran.planOrder) {
            if (!started) { if (n != from.surah) continue; started = true }
            val s = Quran.surah(n)
            val startA = if (n == from.surah) from.ayah else memorized(n) + 1
            for (a in startA..s.ayahs) {
                if (a <= memorized(n)) continue
                out += AyahRef(n, a)
                acc += if (quotaUnit == "ayah") 1.0 else s.pages / s.ayahs
                if (acc >= amount - 1e-9) return out
            }
        }
        return out
    }

    /** "أسبق": آيات إضافية بعد ورد النهاردة (بالآيات) */
    fun extraAyahs(count: Int = 5, exclude: Set<AyahRef> = emptySet()): List<AyahRef> {
        val res = ArrayList<AyahRef>()
        for (n in Quran.planOrder) {
            val s = Quran.surah(n)
            for (a in (memorized(n) + 1)..s.ayahs) {
                val r = AyahRef(n, a)
                if (r in exclude) continue
                res += r; if (res.size >= count) return res
            }
        }
        return res
    }

    /** أيام متتالية فيها حفظ */
    fun streak(): Int {
        val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = java.util.Calendar.getInstance()
        var n = 0
        if (doneOn(f.format(cal.time)) == 0) cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        while (doneOn(f.format(cal.time)) > 0) { n++; cal.add(java.util.Calendar.DAY_OF_YEAR, -1) }
        return n
    }

    // ---------------- الآيات اللي أثّرت فيّا ----------------
    fun favorites(): List<Favorite> {
        val a = JSONArray(p.getString("favs", "[]"))
        return (0 until a.length()).mapNotNull {
            val o = a.getJSONObject(it)
            AyahRef.parse(o.getString("k"))?.let { r -> Favorite(r, o.optString("note"), o.optLong("t")) }
        }
    }

    private fun saveFavs(l: List<Favorite>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("k", it.ref.key()).put("note", it.note).put("t", it.date)) }
        p.edit().putString("favs", a.toString()).apply(); changed()
    }

    fun isFavorite(r: AyahRef) = favorites().any { it.ref == r }
    fun addFavorite(r: AyahRef, note: String = "") {
        val l = favorites().filter { it.ref != r }
        saveFavs(listOf(Favorite(r, note, System.currentTimeMillis())) + l)
    }
    fun updateNote(r: AyahRef, note: String) = saveFavs(favorites().map { if (it.ref == r) it.copy(note = note) else it })
    fun removeFavorite(r: AyahRef) = saveFavs(favorites().filter { it.ref != r })

    // ---------------- الإعدادات ----------------
    var progressStyle: Int
        get() = p.getInt("pstyle", 0)
        set(v) { p.edit().putInt("pstyle", v).apply(); changed() }
    /** مصدر ودجت الآيات: "fav" أو "all" */
    var widgetSource: String
        get() = p.getString("wsrc", "fav")!!
        set(v) { p.edit().putString("wsrc", v).apply(); changed() }
    var tafsirSource: String
        get() = p.getString("tsrc", "ibnkathir")!!
        set(v) { p.edit().putString("tsrc", v).apply(); changed() }
    var reduceMotion: Boolean
        get() = p.getBoolean("rmotion", false)
        set(v) { p.edit().putBoolean("rmotion", v).apply(); changed() }
    var mushafPage: Int
        get() = p.getInt("mpage", 1)
        set(v) { p.edit().putInt("mpage", v).apply() }
    var ayahFontSize: Int
        get() = p.getInt("afs", 26)
        set(v) { p.edit().putInt("afs", v.coerceIn(18, 44)).apply(); changed() }
    var startDate: Long
        get() = p.getLong("start", 0L).let { if (it == 0L) { val n = System.currentTimeMillis(); p.edit().putLong("start", n).apply(); n } else it }
        set(v) { p.edit().putLong("start", v).apply() }

    /** مؤشر الودجت رقم ١ (بيتقلب كل ربع ساعة أو بالضغط) */
    var widgetTick: Long
        get() = p.getLong("wtick", 0L)
        set(v) { p.edit().putLong("wtick", v).apply() }
}
