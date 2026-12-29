package com.m7mdov.studyplan;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** كل منطق العداد والإشعارات والمنبّهات في مكان واحد. */
public final class TimerCore {
    private TimerCore() {}

    static final String CH_LIVE = "timer_live";
    static final String CH_DONE = "timer_done_v1";
    static final String CH_WARN = "leave_warn_v1";

    static final int N_LIVE = 1, N_DONE = 2, N_WARN = 3, N_RESET = 4, N_TEST = 5;

    static final String A_DONE = "com.m7mdov.studyplan.TIMER_DONE";
    static final String A_LEAVE = "com.m7mdov.studyplan.LEAVE_EXPIRED";

    static final long LEAVE_MS = 60_000L;
    static final int GOLD = 0xFFD4AF37;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("timer", Context.MODE_PRIVATE);
    }

    static NotificationManager nm(Context c) {
        return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    // ---------- القنوات ----------
    static void createChannels(Context c) {
        NotificationManager m = nm(c);

        NotificationChannel live = new NotificationChannel(CH_LIVE, "العداد الجاري", NotificationManager.IMPORTANCE_LOW);
        live.setDescription("عدّ تنازلي حي في الإشعارات وعلى شاشة القفل");
        live.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        live.setShowBadge(false);
        m.createNotificationChannel(live);

        NotificationChannel done = new NotificationChannel(CH_DONE, "انتهاء الجلسة", NotificationManager.IMPORTANCE_HIGH);
        done.setDescription("تنبيه بصوت واهتزاز عند انتهاء وقت البومودورو");
        done.enableVibration(true);
        done.setVibrationPattern(new long[]{0, 500, 250, 500, 250, 900});
        Uri alarm = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (alarm == null) alarm = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        done.setSound(alarm, new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        done.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        m.createNotificationChannel(done);

        NotificationChannel warn = new NotificationChannel(CH_WARN, "تحذير الخروج من التطبيق", NotificationManager.IMPORTANCE_HIGH);
        warn.setDescription("تنبيه عند الخروج من التطبيق أثناء تشغيل العداد");
        warn.enableVibration(true);
        warn.setVibrationPattern(new long[]{0, 300, 150, 300});
        warn.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        m.createNotificationChannel(warn);
    }

    // ---------- أدوات ----------
    static PendingIntent openApp(Context c) {
        Intent i = new Intent(c, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static PendingIntent alarmIntent(Context c, String action, int code) {
        Intent i = new Intent(c, AlarmReceiver.class);
        i.setAction(action);
        return PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static void setAlarm(Context c, long at, PendingIntent pi) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        try {
            boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    static void cancelAlarm(Context c, String action, int code) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(alarmIntent(c, action, code));
    }

    static String clock(long ms) {
        return new SimpleDateFormat("h:mm a", new Locale("ar", "EG")).format(new Date(ms));
    }

    static String mmss(long sec) {
        return String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60);
    }

    // ---------- العداد ----------
    static void start(Context c, String id, String subj, String title, long endAt) {
        prefs(c).edit()
                .putBoolean("running", true).putBoolean("paused", false)
                .putString("id", id).putString("subj", subj).putString("title", title)
                .putLong("endAt", endAt).putLong("leaveAt", 0)
                .commit();
        cancelAlarm(c, A_LEAVE, 2);
        nm(c).cancel(N_WARN);
        nm(c).cancel(N_DONE);
        setAlarm(c, endAt, alarmIntent(c, A_DONE, 1));
        showLive(c);
    }

    static void pause(Context c, String id, String subj, String title, long remainSec) {
        prefs(c).edit()
                .putBoolean("running", false).putBoolean("paused", true)
                .putString("id", id).putString("subj", subj).putString("title", title)
                .putLong("remain", remainSec).putLong("leaveAt", 0)
                .commit();
        cancelAlarm(c, A_DONE, 1);
        cancelAlarm(c, A_LEAVE, 2);
        nm(c).cancel(N_WARN);
        showLive(c);
    }

    static void cancel(Context c) {
        prefs(c).edit().putBoolean("running", false).putBoolean("paused", false).putLong("leaveAt", 0).commit();
        cancelAlarm(c, A_DONE, 1);
        cancelAlarm(c, A_LEAVE, 2);
        nm(c).cancel(N_LIVE);
        nm(c).cancel(N_WARN);
    }

    static boolean isRunning(Context c) {
        SharedPreferences p = prefs(c);
        return p.getBoolean("running", false) && p.getLong("endAt", 0) > System.currentTimeMillis();
    }

    static void showLive(Context c) {
        SharedPreferences p = prefs(c);
        String subj = p.getString("subj", "");
        String title = p.getString("title", "");
        Notification.Builder b = new Notification.Builder(c, CH_LIVE)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(GOLD)
                .setContentTitle(subj)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setContentIntent(openApp(c));
        if (p.getBoolean("running", false)) {
            long endAt = p.getLong("endAt", 0);
            b.setContentText(title + " — جلسة جارية")
                    .setSubText("ينتهي " + clock(endAt))
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setWhen(endAt)
                    .setShowWhen(true);
        } else {
            b.setContentText(title + " — متوقف مؤقتًا")
                    .setSubText("متبقي " + mmss(p.getLong("remain", 0)))
                    .setShowWhen(false);
        }
        nm(c).notify(N_LIVE, b.build());
    }

    /** يُستدعى من المنبّه عند انتهاء الوقت. */
    static void onDone(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.getBoolean("running", false)) return;
        p.edit().putBoolean("running", false).putBoolean("paused", false).putLong("leaveAt", 0).commit();
        cancelAlarm(c, A_LEAVE, 2);
        nm(c).cancel(N_LIVE);
        nm(c).cancel(N_WARN);
        Notification n = new Notification.Builder(c, CH_DONE)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(GOLD)
                .setContentTitle("انتهت الجلسة ✦")
                .setContentText(p.getString("subj", "") + " — " + p.getString("title", ""))
                .setStyle(new Notification.BigTextStyle().bigText(
                        p.getString("subj", "") + " — " + p.getString("title", "") + "\nأحسنت! خذ استراحة ٥ دقائق ثم ابدأ الجلسة التالية."))
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(openApp(c))
                .build();
        nm(c).notify(N_DONE, n);
    }

    // ---------- تحذير الخروج ----------
    static void startLeaveGuard(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.getBoolean("leaveGuard", true)) return;
        if (!isRunning(c)) return;
        if (p.getLong("leaveAt", 0) > 0) return;
        long at = System.currentTimeMillis() + LEAVE_MS;
        p.edit().putLong("leaveAt", at).commit();
        setAlarm(c, at, alarmIntent(c, A_LEAVE, 2));
        Notification n = new Notification.Builder(c, CH_WARN)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(GOLD)
                .setContentTitle("⚠️ ارجع للتطبيق خلال دقيقة")
                .setContentText("وإلا سيتم مسح تقدم جلسة: " + p.getString("title", ""))
                .setStyle(new Notification.BigTextStyle().bigText(
                        "العداد ما زال شغالًا. لو لم ترجع خلال دقيقة سيتم مسح تقدم جلسة: "
                                + p.getString("subj", "") + " — " + p.getString("title", "")))
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(at)
                .setShowWhen(true)
                .setTimeoutAfter(LEAVE_MS + 2000)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(openApp(c))
                .build();
        nm(c).notify(N_WARN, n);
    }

    /** عند الرجوع للتطبيق: إمّا رجع في الوقت، أو يُمسح التقدم. */
    static void onReturn(Context c) {
        SharedPreferences p = prefs(c);
        long at = p.getLong("leaveAt", 0);
        if (at <= 0) return;
        if (System.currentTimeMillis() < at && isRunning(c)) {
            p.edit().putLong("leaveAt", 0).putBoolean("evReturned", true).commit();
            cancelAlarm(c, A_LEAVE, 2);
            nm(c).cancel(N_WARN);
        } else {
            resetSession(c);
        }
    }

    static void resetSession(Context c) {
        SharedPreferences p = prefs(c);
        if (p.getLong("leaveAt", 0) <= 0) return;
        String id = p.getString("id", "");
        boolean wasRunning = p.getBoolean("running", false);
        p.edit().putBoolean("running", false).putBoolean("paused", false).putLong("leaveAt", 0)
                .putString("evReset", wasRunning ? id : "").commit();
        cancelAlarm(c, A_DONE, 1);
        cancelAlarm(c, A_LEAVE, 2);
        nm(c).cancel(N_LIVE);
        nm(c).cancel(N_WARN);
        if (!wasRunning) return;
        Notification n = new Notification.Builder(c, CH_WARN)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(GOLD)
                .setContentTitle("تم مسح تقدم الجلسة")
                .setContentText("خرجت من التطبيق أكثر من دقيقة: " + p.getString("title", ""))
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(openApp(c))
                .build();
        nm(c).notify(N_RESET, n);
    }

    static String consumeEvents(Context c) {
        SharedPreferences p = prefs(c);
        JSONObject o = new JSONObject();
        try {
            String r = p.getString("evReset", "");
            if (r != null && !r.isEmpty()) o.put("reset", r);
            if (p.getBoolean("evReturned", false)) o.put("returned", true);
        } catch (Exception ignored) {}
        p.edit().remove("evReset").remove("evReturned").apply();
        return o.toString();
    }

    static void test(Context c) {
        Notification n = new Notification.Builder(c, CH_DONE)
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(GOLD)
                .setContentTitle("تجربة الإشعارات ✦")
                .setContentText("الإشعارات والصوت والاهتزاز تعمل بنجاح")
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(openApp(c))
                .build();
        nm(c).notify(N_TEST, n);
    }
}
