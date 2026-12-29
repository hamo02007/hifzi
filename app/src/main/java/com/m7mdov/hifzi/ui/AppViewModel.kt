package com.m7mdov.hifzi.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.m7mdov.hifzi.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface AppEvent {
    data class Memorize(val refs: List<AyahRef>) : AppEvent
    data class UnmarkFrom(val ref: AyahRef) : AppEvent
    data class ToggleFav(val ref: AyahRef) : AppEvent
    data class AddFav(val ref: AyahRef, val note: String) : AppEvent
    data class RemoveFav(val ref: AyahRef) : AppEvent
    data class UpdateNote(val ref: AyahRef, val note: String) : AppEvent
    data class SurahFull(val surah: Int, val full: Boolean) : AppEvent
    data class Review(val surah: Int, val which: Int, val value: Boolean) : AppEvent
    data class ChangeSettings(val change: (Settings) -> Settings) : AppEvent
    data class StartKhatma(val days: Int) : AppEvent
    data class KhatmaDone(val n: Int) : AppEvent
    data class Bookmark(val page: Int) : AppEvent
    data object EndKhatma : AppEvent
    data object Advance : AppEvent
    data object NewsSeen : AppEvent
}

/** MVI: حالة واحدة StateFlow + أحداث */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    val state: StateFlow<UserData> = Hifz.state
    init { viewModelScope.launch(Dispatchers.IO) { Hifz.ensureInit(app) } }
    fun onEvent(e: AppEvent) = when (e) {
        is AppEvent.Memorize -> Hifz.markMemorized(e.refs)
        is AppEvent.UnmarkFrom -> Hifz.unmarkFrom(e.ref)
        is AppEvent.ToggleFav -> Hifz.toggleFavorite(e.ref)
        is AppEvent.AddFav -> Hifz.addFavorite(e.ref, e.note)
        is AppEvent.RemoveFav -> Hifz.removeFavorite(e.ref)
        is AppEvent.UpdateNote -> Hifz.updateNote(e.ref, e.note)
        is AppEvent.SurahFull -> Hifz.setSurahFull(e.surah, e.full)
        is AppEvent.Review -> Hifz.setReview(e.surah, e.which, e.value)
        is AppEvent.ChangeSettings -> Hifz.updateSettings(e.change)
        is AppEvent.StartKhatma -> Hifz.startKhatma(e.days)
        is AppEvent.KhatmaDone -> Hifz.setKhatmaDone(e.n)
        is AppEvent.Bookmark -> Hifz.setBookmark(e.page)
        AppEvent.EndKhatma -> Hifz.endKhatma()
        AppEvent.Advance -> Hifz.advance()
        AppEvent.NewsSeen -> Hifz.markNewsSeen()
    }
}
