package com.m7mdov.hifzi

import android.app.Application
import android.content.Context
import android.util.Log
import com.m7mdov.hifzi.data.Hifz
import com.m7mdov.hifzi.widget.Widgets

class HifziApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { getSharedPreferences("crash", Context.MODE_PRIVATE).edit().putString("last", Log.getStackTraceString(e).take(6000)).commit() }
            prev?.uncaughtException(t, e)
        }
        Hifz.onChanged = { Widgets.updateAll(it) }
    }
}
