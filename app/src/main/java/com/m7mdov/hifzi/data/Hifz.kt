package com.m7mdov.hifzi.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Immutable data class Favorite(val ref: AyahRef, val note: String, val date: Long)

@Immutable data class Settings(
    val quotaQ: Int = 4,              // الورد بأرباع الأوجه (٤ = وجه)
    val progressStyle: Int = 0,
    val widgetSource: String = "fav",
    val tafsir: String = "muyassar",
    val theme: String = "system",     // system / light / dark
    val paper: Int = 1,               // ٠ أبيض · ١ كريمي · ٢ أسود
    val reduceMotion: Boolean = false,
    val reduceTransparency: Boolean = false,
    val glass: String = "auto",
    val fontSize: Int = 26,
    val reminder: Boolean = false,
    val reminderHour: Int = 20
)

/** ختمة قراءة: الصفحات متوزعة على الأيام صفحات كاملة من غير كسور */
@Immutable data class Khatma(val days: Int, val start: Long, val done: Int) {
    fun range(i: Int): IntRange = (1 + i * Quran.PAGES / days)..((i + 1) * Quran.PAGES / days)
    val finished get() = done >= days
}

@Immutable data class UserData(
    val ready: Boolean = false,
    val memorized: List<Int> = List(114) { 0 },
    val review1: List<Boolean> = List(114) { false },
    val review2: List<Boolean> = List(114) { false },
    val doneAt: List<Long> = List(114) { 0L },
    val favorites: List<Favorite> = emptyList(),
    val favKeys: Set<AyahRef> = emptySet(),
    val day: String = "",
    val wird: List<AyahRef> = emptyList(),
    val wirdBase: Int = 0,
    val streak: Int = 0,
    val startDate: Long = 0L,
    val khatma: Khatma? = null,
    val bookmark: Int = 0,
    val seenNews: Int = 0,
    val settings: Settings = Settings()
) {
    fun isMemorized(r: AyahRef) = memorized[r.surah - 1] >= r.ayah
    fun overall(): Float {
        if (Quran.surahs.size < 114) return 0f
        var d = 0.0; var t = 0.0
        for (s in Quran.surahs) { t += s.pages; d += s.pages * memorized[s.n - 1] / s.ayahs }
        return if (t == 0.0) 0f else (d / t).toFloat().coerceIn(0f, 1f)
    }
    fun totalAyahs() = memorized.sum()
    fun completedSurahs() = Quran.surahs.count { memorized[it.n - 1] >= it.ayahs }
    fun wirdDone() = wird.count { isMemorized(it) }
    fun wirdBaseDone() = wird.take(wirdBase).count { isMemorized(it) }
    fun todayFraction() = if (wirdBase == 0) 1f else wirdBaseDone().toFloat() / wirdBase
    fun wirdPages(): List<Int> = wird.map { Quran.pageOf(it) }.distinct()
}

object Hifz {
    const val NEWS_VERSION = 4
    private val _state = MutableStateFlow(UserData())
    val state: StateFlow<UserData> = _state.asStateFlow()
    private lateinit var p: SharedPreferences
    private var app: Context? = null
    var onChanged: ((Context) -> Unit)? = null
    private val main by lazy { Handler(Looper.getMainLooper()) }
    private val notify = Runnable { app?.let { onChanged?.invoke(it) } }

    @Synchronized fun ensureInit(ctx: Context) {
        if (_state.value.ready) return
        app = ctx.applicationContext
        Quran.load(ctx)
        p = ctx.applicationContext.getSharedPreferences("hifzi", Context.MODE_PRIVATE)
        if (p.getLong("start", 0L) == 0L) p.edit().putLong("start", System.currentTimeMillis()).apply()
        val s = Settings(
            quotaQ = p.getInt("quotaQ", 4), progressStyle = p.getInt("pstyle", 0),
            widgetSource = p.getString("wsrc", "fav")!!, tafsir = p.getString("tsrc", "muyassar")!!,
            theme = p.getString("theme", "system")!!, paper = p.getInt("paper", 1),
            reduceMotion = p.getBoolean("rmotion", false), reduceTransparency = p.getBoolean("rtrans", false),
            glass = p.getString("glass", "auto")!!, fontSize = p.getInt("fs", 26),
            reminder = p.getBoolean("rem", false), reminderHour = p.getInt("remh", 20)
        )
        val favs = loadFavs()
        val kd = p.getInt("k_days", 0)
        val base = UserData(
            ready = true,
            memorized = List(114) { p.getInt("m_${it + 1}", 0) },
            review1 = List(114) { p.getBoolean("r1_${it + 1}", false) },
            review2 = List(114) { p.getBoolean("r2_${it + 1}", false) },
            doneAt = List(114) { p.getLong("done_${it + 1}", 0L) },
            favorites = favs, favKeys = favs.map { it.ref }.toSet(),
            startDate = p.getLong("start", System.currentTimeMillis()),
            khatma = if (kd > 0) Khatma(kd, p.getLong("k_start", 0L), p.getInt("k_done", 0)) else null,
            bookmark = p.getInt("bookmark", 0), seenNews = p.getInt("news", 0),
            settings = s
        )
        _state.value = withDay(base.copy(streak = computeStreak()))
    }

    private fun changed() { main.removeCallbacks(notify); main.postDelayed(notify, 600) }
    fun todayStr(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    fun refreshDay() { if (_state.value.ready && _state.value.day != todayStr()) { _state.update { withDay(it) }; changed() } }

    private fun withDay(d: UserData): UserData {
        val t = todayStr()
        val saved = if (p.getString("task_day", "") == t) p.getString("task_list", "") else null
        return if (!saved.isNullOrEmpty()) {
            val l = saved.split(",").mapNotNull { AyahRef.parse(it) }
            d.copy(day = t, wird = l, wirdBase = p.getInt("task_base", l.size))
        } else {
            val l = nextChunk(d.memorized, emptySet(), d.settings.quotaQ)
            p.edit().putString("task_day", t).putString("task_list", l.joinToString(",") { it.key() }).putInt("task_base", l.size).apply()
            d.copy(day = t, wird = l, wirdBase = l.size)
        }
    }

    /** الجزء الجاي في الخطة بحجم الورد (بالأوجه)، من غير ما نقطع آخر سورة لو فاضل منها حتة صغيرة */
    private fun nextChunk(mem: List<Int>, exclude: Set<AyahRef>, quotaQ: Int): List<AyahRef> {
        if (!Quran.hasText) return emptyList()
        val goal = quotaQ / 4f
        val out = ArrayList<AyahRef>(); var acc = 0f
        for (n in Quran.planOrder) {
            val s = Quran.surah(n)
            for (a in (mem[n - 1] + 1)..s.ayahs) {
                val r = AyahRef(n, a); if (r in exclude) continue
                out += r; acc += Quran.weight(r)
                if (acc >= goal) {
                    var tail = 0f; for (b in (a + 1)..s.ayahs) tail += Quran.weight(AyahRef(n, b))
                    if (tail in 0.001f..(goal * .25f)) { for (b in (a + 1)..s.ayahs) out += AyahRef(n, b) }
                    return out
                }
            }
        }
        return out
    }

    fun advance() { _state.update { d ->
        val l = d.wird + nextChunk(d.memorized, d.wird.toSet(), d.settings.quotaQ)
        p.edit().putString("task_list", l.joinToString(",") { it.key() }).apply()
        d.copy(wird = l)
    } }

    private fun setMem(d: UserData, s: Int, v: Int): UserData {
        val su = Quran.surah(s); val nv = v.coerceIn(0, su.ayahs); val before = d.memorized[s - 1]
        if (nv == before) return d
        val e = p.edit().putInt("m_$s", nv)
        val doneAt = d.doneAt.toMutableList()
        if (nv == su.ayahs && doneAt[s - 1] == 0L) { doneAt[s - 1] = System.currentTimeMillis(); e.putLong("done_$s", doneAt[s - 1]) }
        if (nv < su.ayahs) { doneAt[s - 1] = 0L; e.remove("done_$s") }
        val dk = "day_${todayStr()}"
        e.putInt(dk, (p.getInt(dk, 0) + (nv - before)).coerceAtLeast(0)).apply()
        return d.copy(memorized = d.memorized.toMutableList().also { it[s - 1] = nv }, doneAt = doneAt)
    }

    fun markMemorized(refs: List<AyahRef>) {
        _state.update { d0 -> var d = d0
            refs.groupBy { it.surah }.forEach { (s, l) -> val mx = l.maxOf { it.ayah }; if (mx > d.memorized[s - 1]) d = setMem(d, s, mx) }
            d.copy(streak = computeStreak()) }
        changed()
    }
    fun unmarkFrom(r: AyahRef) { _state.update { d -> if (r.ayah <= d.memorized[r.surah - 1]) setMem(d, r.surah, r.ayah - 1) else d }; changed() }
    fun setSurahFull(s: Int, full: Boolean) { _state.update { d -> setMem(d, s, if (full) Quran.surah(s).ayahs else 0).copy(streak = computeStreak()) }; changed() }
    fun setReview(s: Int, which: Int, v: Boolean) {
        p.edit().putBoolean("r${which}_$s", v).apply()
        _state.update { d -> if (which == 1) d.copy(review1 = d.review1.toMutableList().also { it[s - 1] = v }) else d.copy(review2 = d.review2.toMutableList().also { it[s - 1] = v }) }
    }

    private fun computeStreak(): Int {
        val f = SimpleDateFormat("yyyy-MM-dd", Locale.US); val cal = Calendar.getInstance(); var n = 0
        if (p.getInt("day_" + f.format(cal.time), 0) == 0) cal.add(Calendar.DAY_OF_YEAR, -1)
        while (n < 3650 && p.getInt("day_" + f.format(cal.time), 0) > 0) { n++; cal.add(Calendar.DAY_OF_YEAR, -1) }
        return n
    }

    // ---------- آياتي ----------
    private fun loadFavs(): List<Favorite> {
        val a = runCatching { JSONArray(p.getString("favs", "[]")) }.getOrDefault(JSONArray())
        return (0 until a.length()).mapNotNull { val o = a.optJSONObject(it) ?: return@mapNotNull null
            AyahRef.parse(o.optString("k"))?.let { r -> Favorite(r, o.optString("note"), o.optLong("t")) } }
    }
    private fun saveFavs(l: List<Favorite>) {
        val a = JSONArray(); l.forEach { a.put(JSONObject().put("k", it.ref.key()).put("note", it.note).put("t", it.date)) }
        p.edit().putString("favs", a.toString()).apply()
        _state.update { it.copy(favorites = l, favKeys = l.map { f -> f.ref }.toSet()) }; changed()
    }
    fun addFavorite(r: AyahRef, note: String = "") = saveFavs(listOf(Favorite(r, note, System.currentTimeMillis())) + _state.value.favorites.filter { it.ref != r })
    fun removeFavorite(r: AyahRef) = saveFavs(_state.value.favorites.filter { it.ref != r })
    fun toggleFavorite(r: AyahRef) = if (r in _state.value.favKeys) removeFavorite(r) else addFavorite(r)
    fun updateNote(r: AyahRef, note: String) = saveFavs(_state.value.favorites.map { if (it.ref == r) it.copy(note = note) else it })

    // ---------- الختمة والفاصل ----------
    fun startKhatma(days: Int) {
        val k = Khatma(days.coerceIn(1, 604), System.currentTimeMillis(), 0)
        p.edit().putInt("k_days", k.days).putLong("k_start", k.start).putInt("k_done", 0).apply()
        _state.update { it.copy(khatma = k) }
    }
    fun setKhatmaDone(n: Int) { val k = _state.value.khatma ?: return
        val v = n.coerceIn(0, k.days); p.edit().putInt("k_done", v).apply(); _state.update { it.copy(khatma = k.copy(done = v)) } }
    fun endKhatma() { p.edit().remove("k_days").apply(); _state.update { it.copy(khatma = null) } }
    fun setBookmark(page: Int) { p.edit().putInt("bookmark", page).apply(); _state.update { it.copy(bookmark = page) } }
    fun markNewsSeen() { p.edit().putInt("news", NEWS_VERSION).apply(); _state.update { it.copy(seenNews = NEWS_VERSION) } }

    // ---------- الإعدادات ----------
    fun updateSettings(f: (Settings) -> Settings) {
        val old = _state.value.settings; val s = f(old)
        p.edit().putInt("quotaQ", s.quotaQ).putInt("pstyle", s.progressStyle).putString("wsrc", s.widgetSource)
            .putString("tsrc", s.tafsir).putString("theme", s.theme).putInt("paper", s.paper).putBoolean("rmotion", s.reduceMotion)
            .putBoolean("rtrans", s.reduceTransparency).putString("glass", s.glass).putInt("fs", s.fontSize)
            .putBoolean("rem", s.reminder).putInt("remh", s.reminderHour).apply()
        _state.update { it.copy(settings = s) }
        if (s.quotaQ != old.quotaQ) { p.edit().remove("task_day").apply(); _state.update { withDay(it) } }
        if (s.widgetSource != old.widgetSource || s.quotaQ != old.quotaQ) changed()
        if (s.reminder != old.reminder || s.reminderHour != old.reminderHour) app?.let { Reminder.schedule(it, s) }
    }

    fun saveLastPage(page: Int) { if (::p.isInitialized) p.edit().putInt("lastPage", page).apply() }
    fun lastPage(): Int = if (::p.isInitialized) p.getInt("lastPage", 1) else 1
    var widgetTick: Long
        get() = if (::p.isInitialized) p.getLong("wtick", 0L) else 0L
        set(v) { if (::p.isInitialized) p.edit().putLong("wtick", v).apply() }
}

fun quotaLabel(q: Int): String = when (q) {
    1 -> "ربع وجه يوميًا"; 2 -> "نصف وجه يوميًا"; 4 -> "وجه يوميًا"; 8 -> "وجهين يوميًا"
    else -> "${(q / 4).ar()} أوجه يوميًا"
}
