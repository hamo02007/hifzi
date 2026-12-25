package com.m7mdov.hifzi.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.os.Bundle
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.widget.RemoteViews
import androidx.work.*
import com.m7mdov.hifzi.MainActivity
import com.m7mdov.hifzi.R
import com.m7mdov.hifzi.data.*
import java.util.concurrent.TimeUnit

/**
 * الودجتس الأربعة. بنرسم كل ودجت كصورة (Bitmap) عشان نقدر نستخدم الخط العثماني بالتشكيل
 * ونعمل نفس الزجاج: طبقة شفافة فوق خلفية الشاشة + لمعة + حافة متدرجة.
 */
abstract class BaseWidget : AppWidgetProvider() {
    abstract val kind: Int

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        val pr = goAsync()
        Thread {
            try { ids.forEach { WidgetRenderer.update(ctx, mgr, it, kind) } } finally { pr.finish() }
        }.start()
    }

    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, opts: Bundle) {
        onUpdate(ctx, mgr, intArrayOf(id))
    }

    override fun onEnabled(ctx: Context) { WidgetWorker.schedule(ctx) }

    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == ACTION_NEXT) {
            Store.init(ctx)
            Store.widgetTick = Store.widgetTick + 1
            Widgets.updateAll(ctx)
            return
        }
        super.onReceive(ctx, intent)
    }

    companion object { const val ACTION_NEXT = "com.m7mdov.hifzi.NEXT_AYAH" }
}

class FavAyahWidget : BaseWidget() { override val kind = 1 }
class OverallWidget : BaseWidget() { override val kind = 2 }
class TodayWidget : BaseWidget() { override val kind = 3 }
class DailyAyahWidget : BaseWidget() { override val kind = 4 }

object Widgets {
    private val classes = mapOf(1 to FavAyahWidget::class.java, 2 to OverallWidget::class.java,
        3 to TodayWidget::class.java, 4 to DailyAyahWidget::class.java)

    fun updateAll(ctx: Context) {
        val app = ctx.applicationContext
        Thread {
            val mgr = AppWidgetManager.getInstance(app)
            classes.forEach { (k, c) ->
                mgr.getAppWidgetIds(ComponentName(app, c)).forEach { id ->
                    try { WidgetRenderer.update(app, mgr, id, k) } catch (_: Exception) {}
                }
            }
        }.start()
    }
}

/** تحديث كل ربع ساعة (أقل مدة بيسمح بيها أندرويد) */
class WidgetWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
        Store.init(applicationContext)
        Store.widgetTick = Store.widgetTick + 1
        Widgets.updateAll(applicationContext)
        return Result.success()
    }
    companion object {
        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<WidgetWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("hifzi_widgets", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}

object WidgetRenderer {
    private const val GOLD = 0xFFD4AF37.toInt()
    private const val GOLD_SOFT = 0xFFF1D98A.toInt()
    private const val BURG = 0xFF7A1F33.toInt()
    private const val IVORY = 0xFFF5F5F0.toInt()
    private const val MUTED = 0xFFB4B4BC.toInt()

    fun update(ctx: Context, mgr: AppWidgetManager, id: Int, kind: Int) {
        Store.init(ctx)
        val o = mgr.getAppWidgetOptions(id)
        val d = ctx.resources.displayMetrics.density
        val wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250).coerceAtLeast(110)
        val hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 120).coerceAtLeast(110)
        var w = (wDp * d).toInt(); var h = (hDp * d).toInt()
        val maxPx = 700_000f
        if (w * h > maxPx) { val s = Math.sqrt((maxPx / (w * h)).toDouble()).toFloat(); w = (w * s).toInt(); h = (h * s).toInt() }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val k = minOf(w, h) / 160f // معامل حجم
        drawGlass(c, w.toFloat(), h.toFloat(), 22f * k.coerceAtMost(2.2f))
        when (kind) {
            1 -> drawFavAyah(ctx, c, w, h, k)
            2 -> drawOverall(c, w, h, k)
            3 -> drawToday(c, w, h, k)
            else -> drawDaily(ctx, c, w, h, k)
        }
        val rv = RemoteViews(ctx.packageName, R.layout.widget_image)
        rv.setImageViewBitmap(R.id.widget_img, bmp)
        val pi = if (kind == 1) {
            val i = Intent(ctx, FavAyahWidget::class.java).setAction(BaseWidget.ACTION_NEXT)
            PendingIntent.getBroadcast(ctx, 100 + kind, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        } else {
            val i = Intent(ctx, MainActivity::class.java).putExtra("tab", if (kind == 3) 1 else 0)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            PendingIntent.getActivity(ctx, 100 + kind, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        rv.setOnClickPendingIntent(R.id.widget_img, pi)
        mgr.updateAppWidget(id, rv)
    }

    /** الزجاج السائل للودجت: شفاف فوق الخلفية + تدرّج + لمعة + حافة */
    private fun drawGlass(c: Canvas, w: Float, h: Float, r: Float) {
        val rect = RectF(2f, 2f, w - 2f, h - 2f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, w, h, intArrayOf(0x8C16161A.toInt(), 0x80240A12.toInt(), 0x8C0B0B0D.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(rect, r, r, p)
        // توهج ذهبي ناعم في الركن
        p.shader = RadialGradient(w * .85f, h * .1f, maxOf(w, h) * .7f, intArrayOf(0x33D4AF37, 0x00D4AF37), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(rect, r, r, p)
        // لمعة علوية
        p.shader = LinearGradient(0f, 0f, 0f, h * .45f, intArrayOf(0x40FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(rect, r, r, p)
        // الحافة
        p.shader = LinearGradient(0f, 0f, w, h, intArrayOf(0x99FFFFFF.toInt(), 0x14FFFFFF, 0x66FFFFFF), null, Shader.TileMode.CLAMP)
        p.style = Paint.Style.STROKE; p.strokeWidth = 2.2f
        c.drawRoundRect(rect, r, r, p)
    }

    private fun tp(size: Float, color: Int, tf: Typeface? = null, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size; this.color = color
        typeface = tf ?: if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun layout(t: CharSequence, p: TextPaint, width: Int, align: Layout.Alignment = Layout.Alignment.ALIGN_CENTER, spacing: Float = 1.15f) =
        StaticLayout.Builder.obtain(t, 0, t.length, p, width.coerceAtLeast(10))
            .setAlignment(align).setTextDirection(TextDirectionHeuristics.RTL).setLineSpacing(0f, spacing).setIncludePad(true).build()

    private fun drawLayout(c: Canvas, l: StaticLayout, x: Float, y: Float) { c.save(); c.translate(x, y); l.draw(c); c.restore() }

    /** آية بالخط العثماني بحجم تلقائي يملا المساحة */
    private fun drawAyahBlock(ctx: Context, c: Canvas, w: Int, h: Int, k: Float, ref: AyahRef, title: String, footer: String) {
        val pad = (14 * k).toInt().coerceAtLeast(16)
        val tf = Quran.quranFont(ctx)
        val titleP = tp(11f * k.coerceIn(1f, 2f) + 8f, GOLD_SOFT, bold = true)
        val tl = layout(title, titleP, w - 2 * pad)
        drawLayout(c, tl, pad.toFloat(), pad * .7f)
        val footP = tp(10f * k.coerceIn(1f, 2f) + 6f, MUTED)
        val fl = layout(footer, footP, w - 2 * pad)
        val top = pad * .7f + tl.height + 4
        val bottom = h - pad * .6f - fl.height
        val avail = (bottom - top).toInt()
        val text = Quran.ayah(ctx, ref) + " \uFD3F${ref.ayah.ar()}\uFD3E"
        var size = 30f * k.coerceIn(.8f, 2.5f)
        var al = layout(text, tp(size, IVORY, tf), w - 2 * pad, spacing = 1.05f)
        while (al.height > avail && size >= 11f) {
            size *= .9f
            al = layout(text, tp(size, IVORY, tf), w - 2 * pad, spacing = 1.05f)
        }
        if (al.height > avail) {
            // آية طويلة جدًا: نقص ونحط …
            val maxLines = (al.lineCount * avail / al.height).coerceAtLeast(1)
            val end = al.getLineEnd(maxLines - 1)
            al = layout(text.substring(0, end).trimEnd() + " …", tp(size, IVORY, tf), w - 2 * pad, spacing = 1.05f)
        }
        drawLayout(c, al, pad.toFloat(), top + (avail - al.height) / 2f)
        drawLayout(c, fl, pad.toFloat(), bottom)
    }

    private fun drawFavAyah(ctx: Context, c: Canvas, w: Int, h: Int, k: Float) {
        val favs = Store.favorites()
        val useFav = Store.widgetSource == "fav" && favs.isNotEmpty()
        val tick = Store.widgetTick
        val ref = if (useFav) favs.sortedBy { it.date }[(tick % favs.size).toInt()].ref else Quran.randomAyah(tick * 7919 + 13)
        val s = Quran.surah(ref.surah)
        val title = if (useFav) "✦ آية من آياتي" else if (Store.widgetSource == "fav") "✦ آية (أضف آياتك المفضلة)" else "✦ من القرآن الكريم"
        drawAyahBlock(ctx, c, w, h, k, ref, title, "سورة ${s.name} · ${ref.ayah.ar()} · اضغط للتالي")
    }

    private fun drawDaily(ctx: Context, c: Canvas, w: Int, h: Int, k: Float) {
        val day = Store.today()
        val ref = Quran.randomAyah(day.hashCode().toLong() * 31 + 7)
        val s = Quran.surah(ref.surah)
        drawAyahBlock(ctx, c, w, h, k, ref, "✦ آية اليوم", "سورة ${s.name} · رقمها ${s.n.ar()} · الآية ${ref.ayah.ar()}")
    }

    private fun ring(c: Canvas, cx: Float, cy: Float, r: Float, f: Float, stroke: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND }
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        p.color = 0x22FFFFFF
        c.drawArc(oval, 0f, 360f, false, p)
        p.shader = SweepGradient(cx, cy, intArrayOf(GOLD, GOLD_SOFT, BURG, GOLD), null)
        c.save(); c.rotate(-90f, cx, cy)
        c.drawArc(oval, 0f, 360f * f.coerceIn(0f, 1f), false, p)
        c.restore()
    }

    private fun pct(f: Float) = "${(f * 100).toInt().ar()}٪"

    private fun drawProgressCard(c: Canvas, w: Int, h: Int, k: Float, f: Float, title: String, lines: List<String>) {
        val pad = 14f * k.coerceAtLeast(1f)
        val wide = w > h * 1.3f
        val r = (if (wide) h * .34f else minOf(w, h) * .26f)
        val stroke = r * .2f
        val cx = if (wide) w - pad - r - stroke else w / 2f
        val cy = if (wide) h / 2f else pad + r + stroke + 4
        ring(c, cx, cy, r, f, stroke)
        val pp = tp(r * .5f, Color.WHITE, bold = true)
        val pl = layout(pct(f), pp, (r * 2).toInt())
        drawLayout(c, pl, cx - r, cy - pl.height / 2f)
        val txtW = if (wide) (cx - r - stroke - 2 * pad).toInt() else (w - 2 * pad).toInt()
        val sb = StringBuilder()
        val tP = tp(r * .32f + 6f, GOLD_SOFT, bold = true)
        val lP = tp(r * .24f + 5f, IVORY)
        val tl = layout(title, tP, txtW, if (wide) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER)
        lines.forEach { sb.append(it).append('\n') }
        val ll = layout(sb.toString().trimEnd(), lP, txtW, if (wide) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER, 1.3f)
        if (wide) {
            val total = tl.height + ll.height + 6
            // الكلام على يمين الحلقة؟ في العربي: الحلقة يمين والكلام على شمالها
            val x = pad
            val y = (h - total) / 2f
            drawLayout(c, tl, x, y); drawLayout(c, ll, x, y + tl.height + 6)
        } else {
            val y = cy + r + stroke + 6
            if (y + tl.height < h) drawLayout(c, tl, pad, y)
            if (y + tl.height + ll.height < h) drawLayout(c, ll, pad, y + tl.height + 2)
        }
    }

    private fun drawOverall(c: Canvas, w: Int, h: Int, k: Float) {
        drawProgressCard(c, w, h, k, Store.overallFraction(), "تقدّمك الكلي في الحفظ", listOf(
            "${Store.totalAyahsMemorized().ar()} آية من ٦٢٣٦",
            "${Store.completedSurahs().ar()} سورة من ١١٤",
            "🔥 ${Store.streak().ar()} يوم متتالي"))
    }

    private fun drawToday(c: Canvas, w: Int, h: Int, k: Float) {
        val t = Store.todayTask()
        val f = if (t.target == 0) 1f else t.done.toFloat() / t.target
        val first = t.ayahs.firstOrNull()
        drawProgressCard(c, w, h, k, f.coerceAtMost(1f), "ورد النهاردة", listOfNotNull(
            "حفظت ${t.done.ar()} من ${t.target.ar()} آية",
            first?.let { "سورة ${Quran.surah(it.surah).name}" },
            if (t.done > t.target) "سابق بـ ${(t.done - t.target).ar()} 💪" else if (t.done >= t.target && t.target > 0) "خلّصت ✅" else null))
    }
}
