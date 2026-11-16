package com.tvguide.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Appearance page logic: every choice is saved at once, so it applies everywhere without a restart. */
@HiltViewModel
class AppearanceViewModel @Inject constructor(private val preferences: UserPreferencesStore) : ViewModel() {
    /** The saved choice; starts with the choice known at app start so the page never flashes the default. */
    val appearance: StateFlow<Appearance> = preferences.preferences
        .map { it.appearance }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), preferences.lastKnownAppearance)

    /** Picks [accent]; the background stays. */
    fun selectAccent(accent: AccentChoice) = change { it.copy(accent = accent) }

    /** Picks [background]; the accent stays. */
    fun selectBackground(background: BackgroundChoice) = change { it.copy(background = background) }

    /** "Reset to defaults": Violet and Dark. */
    fun resetToDefaults() = change { Appearance.DEFAULT }

    private fun change(transform: (Appearance) -> Appearance) {
        viewModelScope.launch {
            val current = preferences.preferences.first().appearance
            preferences.setAppearance(transform(current))
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
