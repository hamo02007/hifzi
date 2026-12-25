package com.m7mdov.hifzi

import android.app.Application
import com.m7mdov.hifzi.data.Store
import com.m7mdov.hifzi.widget.WidgetWorker
import com.m7mdov.hifzi.widget.Widgets

class HifziApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Store.startDate
        Store.onChanged = { Widgets.updateAll(it) }
        WidgetWorker.schedule(this)
    }
}
