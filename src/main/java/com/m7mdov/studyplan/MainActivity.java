package com.m7mdov.studyplan;

import android.Manifest;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

public class MainActivity extends Activity {

    private WebView web;
    private boolean started = false;
    private boolean internalNav = false; // فتح الإعدادات من داخل التطبيق لا يُحسب خروجًا
    private final Handler handler = new Handler(Looper.getMainLooper());
    private BroadcastReceiver unlockReceiver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TimerCore.createChannels(this);

        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);

        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        web.setOverScrollMode(WebView.OVER_SCROLL_NEVER);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100); // حجم الخط ثابت مهما كان إعداد خط النظام، حتى لا يتكسر التصميم
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(), "Android");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");

        askNotificationPermission();

        // لو الشاشة اتقفلت والعداد شغال، ثم فتح القفل وراح لتطبيق تاني بدل ما يرجع لنا = خروج
        unlockReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                handler.postDelayed(() -> {
                    if (!started) TimerCore.startLeaveGuard(MainActivity.this);
                }, 1500);
            }
        };
        IntentFilter f = new IntentFilter(Intent.ACTION_USER_PRESENT);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(unlockReceiver, f, Context.RECEIVER_EXPORTED);
        else registerReceiver(unlockReceiver, f);
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        internalNav = false;
        TimerCore.onReturn(this);
        applyScreen();
        if (web != null) web.evaluateJavascript("window.onNativeResume&&window.onNativeResume()", null);
    }

    @Override
    protected void onStop() {
        super.onStop();
        started = false;
        if (isChangingConfigurations() || internalNav) return;
        // ننتظر لحظة: لو السبب إن الشاشة انطفت/اتقفلت فده مش خروج
        handler.postDelayed(() -> {
            if (started) return;
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            if (pm.isInteractive() && !km.isKeyguardLocked()) TimerCore.startLeaveGuard(MainActivity.this);
        }, 700);
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(unlockReceiver); } catch (Exception ignored) {}
        if (web != null) web.destroy();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("(window.onNativeBack&&window.onNativeBack())?'1':'0'", v -> {
            if (v == null || !v.contains("1")) moveTaskToBack(true);
        });
    }

    // ---------- الشاشة ----------
    private void applyScreen() {
        SharedPreferences p = TimerCore.prefs(this);
        boolean keep = p.getBoolean("keepOn", false) && TimerCore.isRunning(this);
        runOnUiThread(() -> {
            if (keep) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(keep);
        });
    }

    private void setDim(boolean on) {
        runOnUiThread(() -> {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.screenBrightness = on ? 0.01f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
            getWindow().setAttributes(lp);
        });
    }

    // ---------- الصلاحيات ----------
    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
    }

    private void openNotificationSettings() {
        Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
        i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        internalNav = true;
        startActivity(i);
    }

    // ---------- الجسر مع صفحة الويب ----------
    private class Bridge {
        @JavascriptInterface public boolean isNative() { return true; }

        @JavascriptInterface
        public void start(String id, String subj, String title, String endAt) {
            TimerCore.start(MainActivity.this, id, subj, title, Long.parseLong(endAt));
            applyScreen();
        }

        @JavascriptInterface
        public void pause(String id, String subj, String title, String remainSec) {
            TimerCore.pause(MainActivity.this, id, subj, title, Long.parseLong(remainSec));
            applyScreen();
            setDim(false);
        }

        @JavascriptInterface
        public void cancel() {
            TimerCore.cancel(MainActivity.this);
            applyScreen();
            setDim(false);
        }

        @JavascriptInterface
        public void settings(String json) {
            try {
                JSONObject o = new JSONObject(json);
                TimerCore.prefs(MainActivity.this).edit()
                        .putBoolean("keepOn", o.optBoolean("keepOn", false))
                        .putBoolean("aod", o.optBoolean("aod", true))
                        .putBoolean("leaveGuard", o.optBoolean("leave", true))
                        .apply();
            } catch (Exception ignored) {}
            applyScreen();
        }

        @JavascriptInterface public String events() { return TimerCore.consumeEvents(MainActivity.this); }

        @JavascriptInterface public void dim(boolean on) { setDim(on); }

        @JavascriptInterface
        public String notifStatus() {
            return TimerCore.nm(MainActivity.this).areNotificationsEnabled() ? "granted" : "denied";
        }

        @JavascriptInterface
        public void requestNotif() {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33
                        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        && shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                    askNotificationPermission();
                } else if (!TimerCore.nm(MainActivity.this).areNotificationsEnabled()) {
                    if (Build.VERSION.SDK_INT >= 33
                            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            && !TimerCore.prefs(MainActivity.this).getBoolean("askedOnce", false)) {
                        TimerCore.prefs(MainActivity.this).edit().putBoolean("askedOnce", true).apply();
                        askNotificationPermission();
                    } else {
                        openNotificationSettings();
                    }
                }
            });
        }

        @JavascriptInterface public void test() { TimerCore.test(MainActivity.this); }

        @JavascriptInterface
        public void openAppSettings() {
            runOnUiThread(() -> {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
                internalNav = true;
                startActivity(i);
            });
        }
    }
}
