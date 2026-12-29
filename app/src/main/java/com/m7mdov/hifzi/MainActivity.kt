package com.m7mdov.hifzi

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m7mdov.hifzi.data.*
import com.m7mdov.hifzi.ui.*
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()
    private val startTab = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        startTab.intValue = intent?.getIntExtra("tab", 0) ?: 0
        val crash = getSharedPreferences("crash", Context.MODE_PRIVATE).let { sp -> sp.getString("last", null).also { if (it != null) sp.edit().remove("last").apply() } }
        setContent {
            val d by vm.state.collectAsStateWithLifecycle()
            HifziTheme(d.settings.theme) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    if (!d.ready) Splash() else App(d, vm::onEvent, startTab)
                    var c by remember { mutableStateOf(crash) }
                    c?.let { CrashDialog(it) { c = null } }
                }
            }
        }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); startTab.intValue = intent.getIntExtra("tab", startTab.intValue) }
    override fun onResume() { super.onResume(); Hifz.refreshDay() }
}

@Composable private fun Splash() {
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize().background(p.bg), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("حِفظي", style = T.largeTitle, color = p.title); Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(color = p.button, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
        }
    }
}

private fun weakDevice(ctx: Context): Boolean {
    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    return am.isLowRamDevice || Build.VERSION.SDK_INT < 31 || mi.totalMem < 3L * 1024 * 1024 * 1024 || Runtime.getRuntime().availableProcessors() < 6
}

private sealed interface Sheet {
    data class Tafsir(val ref: AyahRef) : Sheet
    data class Actions(val ref: AyahRef) : Sheet
    data class Note(val fav: Favorite) : Sheet
    data object Index : Sheet
    data object GoTo : Sheet
    data class AddFav(val surah: Int) : Sheet
    data object Style : Sheet
    data object NewKhatma : Sheet
}

private val Tabs = listOf(
    TabItem("ورد اليوم", Icons.Filled.Home), TabItem("المصحف", Icons.Filled.Menu), TabItem("الختمة", Icons.Filled.DateRange),
    TabItem("آياتي", Icons.Filled.Favorite), TabItem("المزيد", Icons.Filled.MoreVert)
)
/** صفحات فرعية فوق التبويبات */
private enum class Sub { None, Wird, Plan, Settings, News }

@Composable
fun App(d: UserData, on: (AppEvent) -> Unit, tab: MutableIntState) {
    val p = LocalPalette.current; val ctx = LocalContext.current; val s = d.settings
    val weak = remember { weakDevice(ctx) }
    val glass = remember(s.glass, s.reduceTransparency, s.reduceMotion, weak) {
        GlassConfig(blur = when (s.glass) { "full" -> true; "saver" -> false; else -> !weak }, opaque = s.reduceTransparency, motion = !s.reduceMotion)
    }
    val haze = rememberHazeState()
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var sub by remember { mutableStateOf(if (d.seenNews < Hifz.NEWS_VERSION) Sub.News else Sub.None) }
    var hide by remember { mutableStateOf(false) }
    var liveFont by remember { mutableStateOf<Int?>(null) }
    val fontSize = liveFont ?: s.fontSize
    val scope = rememberCoroutineScope()

    val reader = rememberPagerState(initialPage = (Hifz.lastPage() - 1).coerceIn(0, Quran.PAGES - 1)) { Quran.PAGES }
    val wirdPages = remember(d.wird) { d.wirdPages() }
    val wirdPagesState = rememberUpdatedState(wirdPages)
    val wird = rememberPagerState { wirdPagesState.value.size }
    LaunchedEffect(reader) { snapshotFlow { reader.settledPage }.distinctUntilChanged().collect { Hifz.saveLastPage(it + 1) } }

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> on(AppEvent.ChangeSettings { it.copy(reminder = ok) }) }
    fun setReminder(v: Boolean) {
        if (v && Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        else on(AppEvent.ChangeSettings { it.copy(reminder = v) })
    }
    fun openPage(page: Int) { sub = Sub.None; tab.intValue = 1; scope.launch { reader.scrollToPage((page - 1).coerceIn(0, Quran.PAGES - 1)) } }
    val onZoom: (Float) -> Unit = { z -> liveFont = (s.fontSize * z).roundToInt().coerceIn(18, 56) }
    val onZoomEnd: () -> Unit = { liveFont?.let { f -> on(AppEvent.ChangeSettings { it.copy(fontSize = f) }) }; liveFont = null }
    val onAyahTap: (AyahRef) -> Unit = { sheet = Sheet.Actions(it) }

    BackHandler(enabled = sheet != null || sub != Sub.None || tab.intValue != 0) {
        when { sheet != null -> sheet = null; sub == Sub.News -> { on(AppEvent.NewsSeen); sub = Sub.None }; sub != Sub.None -> sub = Sub.None; else -> tab.intValue = 0 }
    }
    val top = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() } + 16.dp
    val chromeTop = top + 64.dp

    CompositionLocalProvider(LocalGlass provides glass, LocalHaze provides haze) {
        if (sub == Sub.News) { WhatsNewScreen { on(AppEvent.NewsSeen); sub = Sub.None }; return@CompositionLocalProvider }
        Box(Modifier.fillMaxSize().background(p.bg)) {
            Box(Modifier.fillMaxSize().hazeSource(haze)) {
                when (sub) {
                    Sub.Wird -> WirdContent(wird, wirdPages, d, fontSize, hide, chromeTop, onZoom, onZoomEnd, onAyahTap)
                    Sub.Plan -> PlanContent(d, top, { n, v -> on(AppEvent.SurahFull(n, v)) }, { n, w, v -> on(AppEvent.Review(n, w, v)) })
                    Sub.Settings -> SettingsContent(d, top, rememberCoverage(), { on(AppEvent.ChangeSettings(it)) }, { sheet = Sheet.Style })
                    else -> when (tab.intValue) {
                        1 -> ReaderContent(reader, d, fontSize, chromeTop, onZoom, onZoomEnd, onAyahTap)
                        2 -> KhatmaContent(d, top, { sheet = Sheet.NewKhatma }, ::openPage, { on(AppEvent.KhatmaDone(it)) }, { on(AppEvent.EndKhatma) })
                        3 -> FavoritesContent(d, top, { sheet = Sheet.AddFav(1) }, { sheet = Sheet.Tafsir(it) }, { sheet = Sheet.Note(it) }, { on(AppEvent.RemoveFav(it)) })
                        4 -> MoreContent(d, top, onKhatma = { tab.intValue = 2 }, onBookmark = { if (d.bookmark > 0) openPage(d.bookmark) else tab.intValue = 1 },
                            onSurah = { openPage(Quran.surahStartPage(it)) }, onPlan = { sub = Sub.Plan }, onSettings = { sub = Sub.Settings },
                            onNews = { sub = Sub.News }, onNewKhatma = { sheet = Sheet.NewKhatma }, onReminder = ::setReminder)
                        else -> HomeContent(d, top, { hide = false; sub = Sub.Wird }, { sheet = Sheet.Tafsir(it) }, { sheet = Sheet.Style })
                    }
                }
                if (!Quran.hasText) MissingData()
            }
            when {
                sub == Sub.Wird -> WirdChrome(wirdPages, wird.currentPage, d, hide, { sub = Sub.None }, { hide = !hide }, { on(AppEvent.Memorize(it)) }) {
                    on(AppEvent.Advance)
                    scope.launch { kotlinx.coroutines.delay(80); wird.animateScrollToPage((wirdPagesState.value.size - 1).coerceAtLeast(0)) }
                }
                sub == Sub.Plan || sub == Sub.Settings -> GlassIconButton(Icons.Filled.ArrowForward, "رجوع",
                    Modifier.align(Alignment.TopStart).statusBarsPadding().padding(12.dp)) { sub = Sub.None }
                tab.intValue == 1 -> ReaderChrome(reader, d, liveFont, { sheet = Sheet.Index }, { sheet = Sheet.GoTo },
                    { i -> on(AppEvent.ChangeSettings { it.copy(paper = i) }) }, { pg -> on(AppEvent.Bookmark(if (d.bookmark == pg) 0 else pg)) })
            }
            if (sub == Sub.None) GlassTabBar(Tabs, tab.intValue, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)) { tab.intValue = it }
        }

        when (val sh = sheet) {
            is Sheet.Tafsir -> TafsirSheet(sh.ref, s.tafsir, sh.ref in d.favKeys, { on(AppEvent.ToggleFav(sh.ref)) }) { sheet = null }
            is Sheet.Actions -> AyahActionsSheet(sh.ref, sh.ref in d.favKeys, d.isMemorized(sh.ref),
                onToggleFav = { on(AppEvent.ToggleFav(sh.ref)) }, onTafsir = { sheet = Sheet.Tafsir(sh.ref) },
                onMemorize = { on(AppEvent.Memorize(listOf(sh.ref))); sheet = null }, onUnmark = { on(AppEvent.UnmarkFrom(sh.ref)); sheet = null },
                onBookmark = { on(AppEvent.Bookmark(Quran.pageOf(sh.ref))); sheet = null }, onDismiss = { sheet = null })
            is Sheet.Note -> NoteSheet(sh.fav, { on(AppEvent.UpdateNote(sh.fav.ref, it)); sheet = null }) { sheet = null }
            is Sheet.AddFav -> AddFavoriteSheet(sh.surah, { r, n -> on(AppEvent.AddFav(r, n)); sheet = null }) { sheet = null }
            Sheet.Index -> IndexSheet({ sheet = null }) { sheet = null; openPage(it) }
            Sheet.GoTo -> GoToPageSheet(reader.currentPage + 1, { sheet = null }) { sheet = null; openPage(it) }
            Sheet.Style -> StylePickerSheet(s.progressStyle, remember(d.memorized) { d.overall() }, d.memorized, { i -> on(AppEvent.ChangeSettings { it.copy(progressStyle = i) }) }) { sheet = null }
            Sheet.NewKhatma -> KhatmaSheet({ n -> on(AppEvent.StartKhatma(n)); sheet = null; tab.intValue = 2; sub = Sub.None }) { sheet = null }
            null -> {}
        }
    }
}

@Composable private fun MissingData() {
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize().background(p.bg).padding(32.dp), contentAlignment = Alignment.Center) {
        Text("بيانات المصحف مش موجودة في النسخة دي.", style = T.title3, color = p.text, textAlign = TextAlign.Center)
    }
}

@Composable private fun rememberCoverage(): String {
    val ctx = LocalContext.current
    return remember { runCatching {
        val o = JSONObject(ctx.assets.open("meta/tafsir_coverage.json").bufferedReader().use { it.readText() })
        "• التغطية: الميسر ${o.optInt("muyassar").ar()} آية · ابن كثير ${o.optInt("ibnkathir").ar()} آية"
    }.getOrDefault("") }
}
