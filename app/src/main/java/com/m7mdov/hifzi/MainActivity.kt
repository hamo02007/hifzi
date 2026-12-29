package com.m7mdov.hifzi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.m7mdov.hifzi.data.AppStore
import com.m7mdov.hifzi.ui.HifziRoot

class MainActivity : ComponentActivity() {
    private val store by lazy { AppStore.get(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { HifziRoot(store) }
    }

    override fun onResume() {
        super.onResume()
        store.refreshDay()
    }
}
