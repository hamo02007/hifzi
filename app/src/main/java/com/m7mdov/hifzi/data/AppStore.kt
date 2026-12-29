package com.m7mdov.hifzi.data

import android.content.Context
import androidx.compose.runtime.Immutable
import com.m7mdov.hifzi.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

@Immutable
data class SavedAyah(
    val surah: Int,
    val ayah: Int,
    val note: String,
    val tafsir: Int,
    val addedAt: Long,
) {
    val key: Long get() = surah * 1000L + ayah
}

@Immutable
data class AppState(
    val paletteId: String = "noor",
    val progressStyle: Int = 1,
    val readingMode: Int = 0,
    val fontScale: Float = 1f,
    val startPage: Int = 1,
    val pagesPerDay: Int = 1,
    val memorized: Int = 0,
    val todayBase: Int = 0,
    val day: String = "",
    val saved: List<SavedAyah> = emptyList(),
    val widgetSource: Int = 0,
    val seenVersion: String = "",
) {
    val totalPages: Int get() = (PAGES - startPage + 1).coerceAtLeast(1)
    val doneToday: Int get() = (memorized - todayBase).coerceAtLeast(0)
    val todayProgress: Float get() = (doneToday.toFloat() / pagesPerDay).coerceIn(0f, 1f)
    val totalProgress: Float get() = (memorized.toFloat() / totalPages).coerceIn(0f, 1f)
    val finished: Boolean get() = memorized >= totalPages
    val nextPage: Int get() = (startPage + memorized).coerceAtMost(PAGES)
    val todayFrom: Int get() = (startPage + todayBase).coerceAtMost(PAGES)
    val todayTo: Int get() = (todayFrom + pagesPerDay - 1).coerceAtMost(PAGES)
    val todayComplete: Boolean get() = doneToday >= pagesPerDay

    companion object {
        const val PAGES = 604
    }
}

class AppStore private constructor(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("hifzi", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read().rolled())
    val state: StateFlow<AppState> = _state.asStateFlow()

    var lastReadPage: Int
        get() = prefs.getInt("last_page", 1)
        set(value) {
            prefs.edit().putInt("last_page", value).apply()
        }

    private fun today(): String = LocalDate.now().toString()

    private fun AppState.rolled(): AppState =
        if (day == today()) this else copy(day = today(), todayBase = memorized)

    private fun mutate(widgets: Boolean, f: (AppState) -> AppState) {
        val before = _state.value
        _state.update { f(it.rolled()) }
        val after = _state.value
        if (after != before) {
            write(after)
            if (widgets) WidgetUpdater.refreshAll(app)
        }
    }

    /** يُستدعى عند فتح التطبيق: يبدأ يوم جديد للورد لو اتغير التاريخ. */
    fun refreshDay(fromWidget: Boolean = false) = mutate(widgets = !fromWidget) { it }

    fun setPalette(id: String) = mutate(true) { it.copy(paletteId = id) }
    fun setProgressStyle(style: Int) = mutate(true) { it.copy(progressStyle = style) }
    fun setReadingMode(mode: Int) = mutate(false) { it.copy(readingMode = mode) }
    fun setFontScale(scale: Float) = mutate(false) { it.copy(fontScale = scale.coerceIn(0.8f, 1.35f)) }
    fun setPagesPerDay(n: Int) = mutate(true) { it.copy(pagesPerDay = n.coerceIn(1, 20)) }
    fun setWidgetSource(src: Int) = mutate(true) { it.copy(widgetSource = src) }
    fun markSeen(version: String) = mutate(false) { it.copy(seenVersion = version) }

    fun setStartPage(page: Int) = mutate(true) {
        it.copy(startPage = page.coerceIn(1, AppState.PAGES), memorized = 0, todayBase = 0)
    }

    fun memorizePage() = mutate(true) { if (it.finished) it else it.copy(memorized = it.memorized + 1) }

    fun undoPage() = mutate(true) {
        val m = (it.memorized - 1).coerceAtLeast(0)
        it.copy(memorized = m, todayBase = it.todayBase.coerceAtMost(m))
    }

    fun saveAyah(a: SavedAyah) = mutate(true) { s ->
        val existing = s.saved.firstOrNull { it.key == a.key }
        val item = if (existing != null) a.copy(addedAt = existing.addedAt) else a
        s.copy(saved = listOf(item) + s.saved.filter { it.key != a.key })
    }

    fun removeAyah(key: Long) = mutate(true) { s -> s.copy(saved = s.saved.filter { it.key != key }) }

    private fun read(): AppState {
        val saved = runCatching {
            val arr = JSONArray(prefs.getString("saved", "[]"))
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                SavedAyah(o.getInt("s"), o.getInt("a"), o.optString("n"), o.optInt("t"), o.optLong("d"))
            }
        }.getOrDefault(emptyList())
        return AppState(
            paletteId = prefs.getString("palette", "noor") ?: "noor",
            progressStyle = prefs.getInt("progress_style", 1),
            readingMode = prefs.getInt("reading_mode", 0),
            fontScale = prefs.getFloat("font_scale", 1f),
            startPage = prefs.getInt("start_page", 1),
            pagesPerDay = prefs.getInt("per_day", 1),
            memorized = prefs.getInt("memorized", 0),
            todayBase = prefs.getInt("today_base", 0),
            day = prefs.getString("day", "") ?: "",
            saved = saved,
            widgetSource = prefs.getInt("widget_source", 0),
            seenVersion = prefs.getString("seen_version", "") ?: "",
        )
    }

    private fun write(s: AppState) {
        val arr = JSONArray()
        s.saved.forEach {
            arr.put(JSONObject().put("s", it.surah).put("a", it.ayah).put("n", it.note).put("t", it.tafsir).put("d", it.addedAt))
        }
        prefs.edit()
            .putString("palette", s.paletteId)
            .putInt("progress_style", s.progressStyle)
            .putInt("reading_mode", s.readingMode)
            .putFloat("font_scale", s.fontScale)
            .putInt("start_page", s.startPage)
            .putInt("per_day", s.pagesPerDay)
            .putInt("memorized", s.memorized)
            .putInt("today_base", s.todayBase)
            .putString("day", s.day)
            .putString("saved", arr.toString())
            .putInt("widget_source", s.widgetSource)
            .putString("seen_version", s.seenVersion)
            .apply()
    }

    companion object {
        @Volatile
        private var instance: AppStore? = null

        fun get(context: Context): AppStore = instance ?: synchronized(this) {
            instance ?: AppStore(context).also { instance = it }
        }
    }
}
