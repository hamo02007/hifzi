package com.m7mdov.hifzi.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.*
import android.os.Bundle
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.work.*
import com.m7mdov.hifzi.MainActivity
import com.m7mdov.hifzi.R
import com.m7mdov.hifzi.data.*
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * الودجتس الأربعة. الويدجت ما بتدعمش blur حقيقي، فالزجاج "مُحاكى" (طبقة شفافة + لمعة + حافة ضوء)
 * ونص المصحف بيترسم Bitmap بالخط العثماني. التحديث كله في خيط خلفي.
 */
object Widgets {
    const val ACTION_NEXT = "com.m7mdov.hifzi.NEXT_AYAH"
    private const val ROTATE = 15 * 60 * 1000L

    fun updateAll(ctx: Context) {
        val m = AppWidgetManager.getInstance(ctx)
        listOf(AyahWidget::class.java, OverallWidget::class.java, TodayWidget::class.java, DailyWidget::class.java).forEach { c ->
            val ids = m.getAppWidgetIds(ComponentName(ctx, c))
            if (ids.isNotEmpty()) ctx.sendBroadcast(Intent(ctx, c).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }

    private fun dark(ctx: Context) = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    private fun ink(ctx: Context) = if (dark(ctx)) 0xFFF0E4D0.toInt() else 0xFF2E251C.toInt()
    private fun accent(ctx: Context) = if (dark(ctx)) 0xFFCDBDA4.toInt() else 0xFF6F6455.toInt()
    private fun dp(ctx: Context, v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics)

    private fun sizePx(ctx: Context, m: AppWidgetManager, id: Int): Pair<Int, Int> {
        val o = m.getAppWidgetOptions(id)
        val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250).takeIf { it > 0 } ?: 250
        val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180).takeIf { it > 0 } ?: 180
        return dp(ctx, w.toFloat()).toInt() to dp(ctx, h.toFloat()).toInt()
    }

    /** نص عثماني مشكّل → Bitmap؛ حد أقصى ١٥٠ ألف بكسل عشان ذاكرة الأجهزة الضعيفة وحدود النقل */
    private fun ayahBitmap(ctx: Context, text: String, w0: Int, h0: Int): Bitmap {
        val k = minOf(1f, kotlin.math.sqrt(150_000f / (w0.toFloat() * h0)))
        val w = (w0 * k).toInt().coerceAtLeast(100); val h = (h0 * k).toInt().coerceAtLeast(50)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Quran.quranFont(ctx); color = ink(ctx) }
        var size = dp(ctx, 26f) * k
        var layout: StaticLayout
        do {
            tp.textSize = size
            layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, w).setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setTextDirection(TextDirectionHeuristics.RTL).setLineSpacing(0f, 1.25f).build()
            size *= .9f
        } while (layout.height > h && size > dp(ctx, 10f) * k)
        val lh = layout.height.coerceIn(1, h)
        return Bitmap.createBitmap(w, lh, Bitmap.Config.ARGB_8888).also { val c = Canvas(it); c.clipRect(0, 0, w, lh); layout.draw(c) }
    }

    private fun ringBitmap(ctx: Context, f: Float, px: Int): Bitmap {
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        val sw = px * .1f; val r = RectF(sw, sw, px - sw, px - sw)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND }
        p.color = (accent(ctx) and 0x00FFFFFF) or 0x33000000; c.drawArc(r, 0f, 360f, false, p)
        p.color = accent(ctx); if (f > 0f) c.drawArc(r, -90f, 360f * f.coerceIn(.005f, 1f), false, p)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink(ctx); textSize = px * .22f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        c.drawText("٪${(f * 100).toInt().ar()}", px / 2f, px / 2f - (tp.descent() + tp.ascent()) / 2, tp)
        return b
    }

    private fun openApp(ctx: Context, tab: Int, req: Int) = PendingIntent.getActivity(ctx, req,
        Intent(ctx, MainActivity::class.java).putExtra("tab", tab).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun ayahViews(ctx: Context, m: AppWidgetManager, id: Int, title: String, ref: AyahRef, refLine: String): RemoteViews {
        val (w, h) = sizePx(ctx, m, id)
        val v = RemoteViews(ctx.packageName, R.layout.widget_ayah)
        v.setTextViewText(R.id.w_title, title)
        v.setImageViewBitmap(R.id.w_ayah, ayahBitmap(ctx, Quran.text(ref) + " \uFD3F${ref.ayah.ar()}\uFD3E",
            (w - dp(ctx, 32f).toInt()).coerceAtLeast(160), (h - dp(ctx, 60f).toInt()).coerceAtLeast(80)))
        v.setTextViewText(R.id.w_ref, refLine)
        return v
    }

    /** ١) آية من آياتي أو من القرآن كله — بتتغير كل ربع ساعة، والضغطة بتجيب اللي بعدها */
    fun ayah(ctx: Context, m: AppWidgetManager, id: Int) {
        val d = Hifz.state.value
        val bucket = System.currentTimeMillis() / ROTATE + Hifz.widgetTick
        val fromFav = d.settings.widgetSource == "fav" && d.favorites.isNotEmpty()
        val ref = if (fromFav) d.favorites[(bucket % d.favorites.size).toInt()].ref else Quran.randomAyah(bucket * 7919 + 13)
        val v = ayahViews(ctx, m, id, if (fromFav) "من آياتي" else "آية من القرآن", ref, "سورة ${Quran.surah(ref.surah).name} · ${ref.ayah.ar()}")
        v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getBroadcast(ctx, 1, Intent(ctx, AyahWidget::class.java).setAction(ACTION_NEXT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        m.updateAppWidget(id, v)
    }

    /** ٢) التقدّم الكلي */
    fun overall(ctx: Context, m: AppWidgetManager, id: Int) {
        val d = Hifz.state.value
        val v = RemoteViews(ctx.packageName, R.layout.widget_progress)
        v.setImageViewBitmap(R.id.w_ring, ringBitmap(ctx, d.overall(), dp(ctx, 76f).toInt()))
        v.setTextViewText(R.id.w_title, "تقدّمك في الحفظ")
        v.setTextViewText(R.id.w_value, "${d.totalAyahs().ar()} آية")
        v.setTextViewText(R.id.w_sub, "${d.completedSurahs().ar()} سورة من ١١٤ · ${d.streak.ar()} يوم متتالي")
        v.setOnClickPendingIntent(R.id.w_root, openApp(ctx, 0, 2))
        m.updateAppWidget(id, v)
    }

    /** ٣) تقدّم النهاردة */
    fun today(ctx: Context, m: AppWidgetManager, id: Int) {
        Hifz.refreshDay(); val d = Hifz.state.value
        val v = RemoteViews(ctx.packageName, R.layout.widget_progress)
        v.setImageViewBitmap(R.id.w_ring, ringBitmap(ctx, d.todayFraction(), dp(ctx, 76f).toInt()))
        v.setTextViewText(R.id.w_title, "ورد النهاردة")
        v.setTextViewText(R.id.w_value, d.wird.firstOrNull()?.let { "سورة ${Quran.surah(it.surah).name}" } ?: "ختمت الخطة")
        v.setTextViewText(R.id.w_sub, com.m7mdov.hifzi.ui.statusLine(d))
        v.setOnClickPendingIntent(R.id.w_root, openApp(ctx, 0, 3))
        m.updateAppWidget(id, v)
    }

    /** ٤) آية اليوم: عشوائية ثابتة طول اليوم + اسم السورة ورقمها */
    fun daily(ctx: Context, m: AppWidgetManager, id: Int) {
        val ref = Quran.randomAyah(Hifz.todayStr().hashCode().toLong() * 31 + 7)
        val v = ayahViews(ctx, m, id, "آية اليوم", ref, "سورة ${Quran.surah(ref.surah).name} · رقمها ${ref.surah.ar()} · الآية ${ref.ayah.ar()}")
        v.setOnClickPendingIntent(R.id.w_root, openApp(ctx, 0, 4))
        m.updateAppWidget(id, v)
    }

    fun scheduleRotation(ctx: Context) = WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("ayah_rotate",
        ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<RotateWorker>(15, TimeUnit.MINUTES).build())
    fun cancelRotation(ctx: Context) = WorkManager.getInstance(ctx).cancelUniqueWork("ayah_rotate")
}

class RotateWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
        val c = applicationContext; Hifz.ensureInit(c)
        val m = AppWidgetManager.getInstance(c)
        m.getAppWidgetIds(ComponentName(c, AyahWidget::class.java)).forEach { Widgets.ayah(c, m, it) }
        return Result.success()
    }
}

abstract class BaseWidget(private val draw: (Context, AppWidgetManager, Int) -> Unit) : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) { bg(ctx) { ids.forEach { draw(ctx, m, it) } } }
    override fun onAppWidgetOptionsChanged(ctx: Context, m: AppWidgetManager, id: Int, o: Bundle) { bg(ctx) { draw(ctx, m, id) } }
    protected fun bg(ctx: Context, block: () -> Unit) {
        val pr = goAsync(); val app = ctx.applicationContext
        thread(name = "widget") { try { Hifz.ensureInit(app); block() } catch (_: Throwable) {} finally { pr.finish() } }
    }
}

class AyahWidget : BaseWidget(Widgets::ayah) {
    override fun onEnabled(ctx: Context) { Widgets.scheduleRotation(ctx) }
    override fun onDisabled(ctx: Context) { Widgets.cancelRotation(ctx) }
    override fun onReceive(ctx: Context, i: Intent) {
        if (i.action == Widgets.ACTION_NEXT) {
            val m = AppWidgetManager.getInstance(ctx)
            bg(ctx) { Hifz.widgetTick = Hifz.widgetTick + 1; m.getAppWidgetIds(ComponentName(ctx, AyahWidget::class.java)).forEach { Widgets.ayah(ctx, m, it) } }
        } else super.onReceive(ctx, i)
    }
}
class OverallWidget : BaseWidget(Widgets::overall)
class TodayWidget : BaseWidget(Widgets::today)
class DailyWidget : BaseWidget(Widgets::daily)
