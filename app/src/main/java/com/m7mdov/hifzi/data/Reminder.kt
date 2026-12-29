package com.m7mdov.hifzi.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.m7mdov.hifzi.MainActivity
import com.m7mdov.hifzi.R
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** المنبّه اليومي بورد الحفظ */
object Reminder {
    fun schedule(ctx: Context, s: Settings) {
        val wm = WorkManager.getInstance(ctx)
        if (!s.reminder) { wm.cancelUniqueWork("reminder"); return }
        val now = Calendar.getInstance()
        val at = (now.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, s.reminderHour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }
        if (at.before(now)) at.add(Calendar.DAY_OF_YEAR, 1)
        val req = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(at.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS).build()
        wm.enqueueUniquePeriodicWork("reminder", ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}

@android.annotation.SuppressLint("MissingPermission")
class ReminderWorker(ctx: Context, p: WorkerParameters) : Worker(ctx, p) {
    override fun doWork(): Result {
        val c = applicationContext
        Hifz.ensureInit(c); Hifz.refreshDay()
        val d = Hifz.state.value
        if (d.wirdBase > 0 && d.wirdBaseDone() >= d.wirdBase) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("wird", "ورد الحفظ", NotificationManager.IMPORTANCE_DEFAULT))
        val pi = PendingIntent.getActivity(c, 9, Intent(c, MainActivity::class.java).putExtra("tab", 0), PendingIntent.FLAG_IMMUTABLE)
        val first = d.wird.firstOrNull()
        val n = NotificationCompat.Builder(c, "wird").setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("ورد النهاردة مستنيك")
            .setContentText(if (first != null) "${quotaLabel(d.settings.quotaQ)} · سورة ${Quran.surah(first.surah).name}" else "راجع محفوظك النهاردة")
            .setContentIntent(pi).setAutoCancel(true).build()
        runCatching { NotificationManagerCompat.from(c).notify(1, n) }
        return Result.success()
    }
}
