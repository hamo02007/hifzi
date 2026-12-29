package com.m7mdov.hifzi

import android.app.Application
import com.m7mdov.hifzi.data.QuranRepository

class HifziApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // تجهيز نص المصحف في الخلفية عشان أول شاشة تفتح فورًا
        Thread { runCatching { QuranRepository.loadSync(this) } }.apply { priority = Thread.MIN_PRIORITY }.start()
    }
}
