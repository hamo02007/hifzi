package com.m7mdov.hifzi.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.m7mdov.hifzi.MainActivity
import com.m7mdov.hifzi.R
import com.m7mdov.hifzi.data.AppStore
import com.m7mdov.hifzi.data.Ayah
import com.m7mdov.hifzi.data.QuranData
import com.m7mdov.hifzi.data.QuranRepository
import com.m7mdov.hifzi.data.ar
import com.m7mdov.hifzi.ui.ayahMarker
import com.m7mdov.hifzi.ui.theme.Hx
import com.m7mdov.hifzi.ui.theme.IslamicPalette
import com.m7mdov.hifzi.ui.theme.IslamicPalettes
import kotlin.math.min
import kotlin.math.roundToInt

object WidgetUpdater {
    private val providers = listOf(
        AyahRotateWidget::class.java,
        TotalProgressWidget::class.java,
        TodayProgressWidget::class.java,
        AyahOfDayWidget::class.java,
    )

    fun refreshAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx) ?: return
        providers.forEach { cls ->
            val ids = runCatching { mgr.getAppWidgetIds(ComponentName(ctx, cls)) }.getOrNull() ?: return@forEach
            if (ids.isNotEmpty()) {
                ctx.sendBroadcast(
                    Intent(ctx, cls).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
                )
            }
        }
    }
}

/** رسم نص الآية بالخط العثماني كصورة (الودجت مبتدعمش الخطوط المخصصة مباشرة). */
object WidgetRender {
    @Volatile
    private var typeface: Typeface? = null

    private fun quranFont(ctx: Context): Typeface =
        typeface ?: (runCatching { ResourcesCompat.getFont(ctx, R.font.amiri_quran) }.getOrNull() ?: Typeface.SERIF).also { typeface = it }

    private fun layout(text: CharSequence, paint: TextPaint, width: Int, maxLines: Int = Int.MAX_VALUE): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(android.text.TextDirectionHeuristics.RTL)
            .setLineSpacing(0f, 1.2f)
            .setIncludePad(true)
            .setMaxLines(maxLines)
            .setEllipsize(if (maxLines == Int.MAX_VALUE) null else TextUtils.TruncateAt.END)
            .build()

    fun ayahBitmap(ctx: Context, text: String, width: Int, maxHeight: Int, color: Int, startPx: Float, minPx: Float): Bitmap {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = quranFont(ctx)
            this.color = color
        }
        var size = startPx
        var l: StaticLayout
        while (true) {
            paint.textSize = size
            l = layout(text, paint, width)
            if (l.height <= maxHeight || size <= minPx) break
            size = (size * 0.9f).coerceAtLeast(minPx)
        }
        if (l.height > maxHeight) {
            val lineH = (l.height.toFloat() / l.lineCount).coerceAtLeast(1f)
            l = layout(text, paint, width, (maxHeight / lineH).toInt().coerceAtLeast(1))
        }
        val bmp = Bitmap.createBitmap(width, min(l.height, maxHeight).coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        l.draw(Canvas(bmp))
        return bmp
    }

    fun progressBitmap(style: Int, progress: Float, w: Int, h: Int, pal: IslamicPalette, density: Float): Bitmap {
        val bmp = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val v = progress.coerceIn(0f, 1f)
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x17FFFFFF }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(w.toFloat(), 0f, 0f, h.toFloat(), pal.accent2.toArgb(), pal.accentDeep.toArgb(), Shader.TileMode.CLAMP)
        }
        when (style) {
            1, 3 -> {
                val sw = min(w, h) * 0.1f
                listOf(track, fill).forEach { it.style = Paint.Style.STROKE; it.strokeWidth = sw; it.strokeCap = Paint.Cap.ROUND }
                if (style == 1) {
                    val d = min(w, h) - sw
                    val r = RectF((w - d) / 2f, (h - d) / 2f, (w + d) / 2f, (h + d) / 2f)
                    c.drawArc(r, 0f, 360f, false, track)
                    if (v > 0f) c.drawArc(r, -90f, -360f * v, false, fill)
                } else {
                    val d = min(w.toFloat() - sw, (h - sw) * 2f)
                    val r = RectF((w - d) / 2f, sw / 2f, (w + d) / 2f, sw / 2f + d)
                    c.drawArc(r, 180f, 180f, false, track)
                    if (v > 0f) c.drawArc(r, 0f, -180f * v, false, fill)
                }
            }
            2 -> {
                val n = 10
                val gap = 4f * density
                val sw = (w - gap * (n - 1)) / n
                val rad = h / 2f
                for (i in 0 until n) {
                    val x = w - (i + 1) * sw - i * gap
                    c.drawRoundRect(RectF(x, 0f, x + sw, h.toFloat()), rad, rad, track)
                    val f = (v * n - i).coerceIn(0f, 1f)
                    if (f > 0f) c.drawRoundRect(RectF(x + sw * (1f - f), 0f, x + sw, h.toFloat()), rad, rad, fill)
                }
            }
            else -> {
                val rad = h / 2f
                c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), rad, rad, track)
                val wv = w * v
                if (wv > 1f) c.drawRoundRect(RectF(w - wv, 0f, w.toFloat(), h.toFloat()), rad, rad, fill)
            }
        }
        return bmp
    }
}

abstract class BaseWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        renderAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle?) {
        renderAsync(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    protected fun renderAsync(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext
        val pending = goAsync()
        Thread {
            try {
                AppStore.get(app).refreshDay(fromWidget = true)
                for (id in ids) runCatching { mgr.updateAppWidget(id, build(app, mgr, id)) }
            } finally {
                pending.finish()
            }
        }.start()
    }

    protected abstract fun build(ctx: Context, mgr: AppWidgetManager, id: Int): RemoteViews

    protected fun palette(ctx: Context): IslamicPalette = IslamicPalettes.byId(AppStore.get(ctx).state.value.paletteId)

    protected fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** مقاس الودجت بالبكسل. */
    protected fun sizePx(ctx: Context, mgr: AppWidgetManager, id: Int, defW: Int, defH: Int): Pair<Int, Int> {
        val o = mgr.getAppWidgetOptions(id)
        val d = ctx.resources.displayMetrics.density
        val wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: defW
        val hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: defH
        return (wDp * d).roundToInt() to (hDp * d).roundToInt()
    }

    protected fun base(ctx: Context, layout: Int, pal: IslamicPalette): RemoteViews =
        RemoteViews(ctx.packageName, layout).apply {
            setInt(R.id.w_tint, "setColorFilter", pal.bg.toArgb())
            setOnClickPendingIntent(R.id.w_root, openApp(ctx))
        }

    protected fun ayahViews(ctx: Context, mgr: AppWidgetManager, id: Int, title: String, ayah: Ayah, q: QuranData): RemoteViews {
        val pal = palette(ctx)
        val rv = base(ctx, R.layout.widget_ayah, pal)
        val d = ctx.resources.displayMetrics.density
        val (w, h) = sizePx(ctx, mgr, id, 300, 160)
        val textW = (w - 36 * d).roundToInt().coerceIn(160, 1000)
        val textH = (h - 70 * d).roundToInt().coerceIn(60, 800)
        val s = q.surah(ayah.surah)
        val bmp = WidgetRender.ayahBitmap(ctx, ayah.text + "\u00A0" + ayahMarker(ayah.number), textW, textH, Hx.Ivory.toArgb(), 24f * d, 12f * d)
        rv.setImageViewBitmap(R.id.w_ayah, bmp)
        rv.setTextViewText(R.id.w_title, title)
        rv.setTextColor(R.id.w_title, pal.accent2.toArgb())
        rv.setTextViewText(R.id.w_ref, "سورة ${s.name} (${s.number.ar()}) • الآية ${ayah.number.ar()}")
        rv.setTextColor(R.id.w_ref, Hx.T2.toArgb())
        return rv
    }

    protected fun progressViews(
        ctx: Context, mgr: AppWidgetManager, id: Int,
        title: String, progress: Float, big: String, sub: String,
    ): RemoteViews {
        val pal = palette(ctx)
        val style = AppStore.get(ctx).state.value.progressStyle
        val rv = base(ctx, R.layout.widget_progress, pal)
        val d = ctx.resources.displayMetrics.density
        val (w, h) = sizePx(ctx, mgr, id, 160, 160)
        val round = style == 1 || style == 3
        val bw: Int
        val bh: Int
        if (round) {
            val side = (min(w, h) - (96 * d).roundToInt()).coerceIn((48 * d).roundToInt(), (220 * d).roundToInt())
            bw = side; bh = if (style == 3) (side * 0.6f).roundToInt() else side
        } else {
            bw = (w - 36 * d).roundToInt().coerceIn((80 * d).roundToInt(), 1000); bh = (12 * d).roundToInt()
        }
        rv.setImageViewBitmap(R.id.w_progress, WidgetRender.progressBitmap(style, progress, bw, bh, pal, d))
        rv.setTextViewText(R.id.w_title, title)
        rv.setTextColor(R.id.w_title, Hx.T2.toArgb())
        rv.setTextViewText(R.id.w_big, big)
        rv.setTextColor(R.id.w_big, pal.accent2.toArgb())
        rv.setTextViewText(R.id.w_sub, sub)
        rv.setTextColor(R.id.w_sub, Hx.T2.toArgb())
        return rv
    }
}

/** ١) آية متجددة كل ربع ساعة: من «آيات أثّرت فيّ» أو من القرآن كله. */
class AyahRotateWidget : BaseWidget() {

    override fun onEnabled(context: Context) = schedule(context)
    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(tick(context))
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        schedule(context)
        super.onUpdate(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TICK) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, AyahRotateWidget::class.java))
            if (ids.isNotEmpty()) renderAsync(context, mgr, ids)
        }
    }

    override fun build(ctx: Context, mgr: AppWidgetManager, id: Int): RemoteViews {
        val q = QuranRepository.loadSync(ctx)
        val st = AppStore.get(ctx).state.value
        val slot = System.currentTimeMillis() / QUARTER
        val fromSaved = st.widgetSource == 0 && st.saved.isNotEmpty()
        val ayah = if (fromSaved) {
            val s = st.saved[Math.floorMod(slot, st.saved.size.toLong()).toInt()]
            q.ayah(s.surah, s.ayah) ?: q.ayahForSlot(slot)
        } else q.ayahForSlot(slot)
        return ayahViews(ctx, mgr, id, if (fromSaved) "آية أثّرت فيّ" else "آية من القرآن", ayah, q)
    }

    companion object {
        const val ACTION_TICK = "com.m7mdov.hifzi.WIDGET_TICK"
        private const val QUARTER = 15 * 60 * 1000L

        private fun tick(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
            ctx, 15,
            Intent(ctx, AyahRotateWidget::class.java).setAction(ACTION_TICK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        fun schedule(ctx: Context) {
            val am = ctx.getSystemService(AlarmManager::class.java) ?: return
            val next = (System.currentTimeMillis() / QUARTER + 1) * QUARTER
            // غير دقيق ومبيصحّيش الجهاز: أوفر للبطارية
            am.setInexactRepeating(AlarmManager.RTC, next, AlarmManager.INTERVAL_FIFTEEN_MINUTES, tick(ctx))
        }
    }
}

/** ٢) التقدم الكلي في الحفظ. */
class TotalProgressWidget : BaseWidget() {
    override fun build(ctx: Context, mgr: AppWidgetManager, id: Int): RemoteViews {
        val st = AppStore.get(ctx).state.value
        val pct = (st.totalProgress * 100f).roundToInt()
        return progressViews(ctx, mgr, id, "تقدّمي في الحفظ", st.totalProgress, "${pct.ar()}٪", "${st.memorized.ar()} من ${st.totalPages.ar()} صفحة")
    }
}

/** ٣) ورد النهاردة. */
class TodayProgressWidget : BaseWidget() {
    override fun build(ctx: Context, mgr: AppWidgetManager, id: Int): RemoteViews {
        val st = AppStore.get(ctx).state.value
        val sub = when {
            st.finished -> "أتممت الخطة"
            st.todayComplete -> "خلّصت ورد النهاردة"
            else -> "فاضل ${(st.pagesPerDay - st.doneToday).ar()} صفحة"
        }
        return progressViews(ctx, mgr, id, "ورد النهاردة", st.todayProgress, "${st.doneToday.ar()}/${st.pagesPerDay.ar()}", sub)
    }
}

/** ٤) آية اليوم: عشوائية تتغير كل يوم. */
class AyahOfDayWidget : BaseWidget() {
    override fun build(ctx: Context, mgr: AppWidgetManager, id: Int): RemoteViews {
        val q = QuranRepository.loadSync(ctx)
        return ayahViews(ctx, mgr, id, "آية اليوم", q.ayahOfDay(), q)
    }
}
