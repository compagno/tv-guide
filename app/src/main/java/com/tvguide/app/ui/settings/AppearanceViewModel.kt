package com.tvguide.app.ui.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.data.local.UserPreferencesStore
import com.tvguide.app.domain.appearance.AccentChoice
import com.tvguide.app.domain.appearance.Appearance
import com.tvguide.app.domain.appearance.BackgroundChoice
import com.tvguide.app.domain.appearance.ColourChoices
import com.tvguide.app.domain.appearance.ColourKind
import com.tvguide.app.domain.appearance.HexColor
import com.tvguide.app.domain.appearance.NewLabelMode
import com.tvguide.app.ui.theme.ColourContrast
import com.tvguide.app.ui.theme.ThemePalette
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

    /** Picks the Custom swatch; the colour chosen earlier (or the default #3A7BFF) is used. */
    fun selectCustomAccent() = change { it.copy(accent = AccentChoice.CUSTOM) }

    /** Saves [color] as the custom colour and selects Custom. The background stays. */
    fun setCustomColor(color: Int) = change { it.copy(accent = AccentChoice.CUSTOM, customColor = color or OPAQUE) }

    /** Applies typed hex text. Returns false (and changes nothing) when it is not six hex digits. */
    fun applyHex(text: String): Boolean {
        val color = HexColor.parse(text) ?: return false
        setCustomColor(color)
        return true
    }

    /** "Reset accent and background": Violet, Dark and the default custom colour. The Like, NEW, star and alert colours stay. */
    fun resetAccentAndBackground() = change { Appearance.DEFAULT.copy(colours = it.colours) }

    /** Saves [color] for [kind] (made opaque). */
    fun setColour(kind: ColourKind, color: Int) = change { it.copy(colours = it.colours.with(kind, color or OPAQUE)) }

    /** Applies typed hex text to [kind]. Returns false (and changes nothing) when it is not six hex digits. */
    fun applyColourHex(kind: ColourKind, text: String): Boolean {
        val color = HexColor.parse(text) ?: return false
        setColour(kind, color)
        return true
    }

    /** Puts [kind] back to its original (NEW also gets the Auto label back). */
    fun resetColour(kind: ColourKind) = change { it.copy(colours = it.colours.reset(kind)) }

    /** "Reset all colours": every colour and the NEW label back to the original. Accent and background stay. */
    fun resetAllColours() = change { it.copy(colours = ColourChoices()) }

    /** Picks the label of the NEW badge. */
    fun setNewLabel(mode: NewLabelMode) = change { it.copy(colours = it.colours.withNewLabel(mode)) }

    /** "Make it readable": moves the lightness of [kind] until it reaches its minimum contrast on the current background. */
    fun makeReadable(kind: ColourKind) = change { current ->
        // Uses the STORED background (the one the page is drawn with), so the contrast is measured where the colour is shown.
        val palette = ThemePalette.of(current)
        val fixed = ColourContrast.makeReadable(kind, Color(current.colours.colour(kind)), palette)
        current.copy(colours = current.colours.with(kind, fixed.toArgb()))
    }

    private fun change(transform: (Appearance) -> Appearance) {
        viewModelScope.launch {
            val current = preferences.preferences.first().appearance
            preferences.setAppearance(transform(current))
        }
    }

    private companion object {
        const val OPAQUE = 0xFF000000.toInt()
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
