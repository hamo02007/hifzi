package com.m7mdov.hifzi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.m7mdov.hifzi.data.Store
import com.m7mdov.hifzi.ui.*

class MainActivity : ComponentActivity() {
    private val startTab = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(this)
        startTab.intValue = intent?.getIntExtra("tab", 0) ?: 0
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme(primary = C.Gold, secondary = C.Burgundy, background = C.Bg, surface = C.Card)) {
                    App(startTab.intValue)
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        startTab.intValue = intent.getIntExtra("tab", 0)
    }
}

@Composable
fun App(initialTab: Int) {
    var tab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var settings by remember { mutableStateOf(false) }
    val tabs = listOf(
        TabItem("الرئيسية", Icons.Filled.Home),
        TabItem("الحفظ", Icons.Filled.Create),
        TabItem("المصحف", Icons.Filled.List),
        TabItem("آياتي", Icons.Filled.Favorite),
        TabItem("الخطة", Icons.Filled.DateRange)
    )
    BackHandler(settings || tab != 0) { if (settings) settings = false else tab = 0 }
    LiquidBackground(Store.reduceMotion) {
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            AnimatedContent(if (settings) -1 else tab, label = "tabs", transitionSpec = {
                (fadeIn(tween(260)) + scaleIn(tween(260), initialScale = .96f)) togetherWith fadeOut(tween(160))
            }) { t ->
                when (t) {
                    -1 -> SettingsScreen { settings = false }
                    0 -> HomeScreen(onGoMemorize = { tab = 1 }, onSettings = { settings = true })
                    1 -> MemorizeScreen()
                    2 -> MushafScreen()
                    3 -> FavoritesScreen()
                    else -> PlanScreen()
                }
            }
            if (!settings) GlassTabBar(tabs, tab, { tab = it },
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp))
        }
    }
}
