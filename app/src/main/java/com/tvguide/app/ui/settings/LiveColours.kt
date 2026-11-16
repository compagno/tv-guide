package com.tvguide.app.ui.settings

import com.tvguide.app.domain.appearance.ColourChoices
import com.tvguide.app.domain.appearance.ColourKind

/**
 * The colours that follow the finger while a slider moves on the Colours page. They are laid over the saved colours so the
 * preview is live, but DataStore is only written when the finger lifts. Pure, so the rules are unit-tested.
 */
data class LiveColours(
    /** Colours shown instead of the saved ones. */
    val values: Map<ColourKind, Int> = emptyMap(),
    /** The colour whose slider is being dragged right now, if any. */
    val dragging: ColourKind? = null,
) {
    /** The slider of [kind] moved to [argb]. */
    fun drag(kind: ColourKind, argb: Int): LiveColours = copy(values = values + (kind to argb), dragging = kind)

    /**
     * The finger lifted from the slider of [kind]. The value stays until the saved colours change, so the preview does not
     * jump back to the old colour for a moment while DataStore catches up.
     */
    fun lift(kind: ColourKind): LiveColours = if (dragging == kind) copy(dragging = null) else this

    /** [saved] with the live colours laid over it. A live value equal to the saved one changes nothing. */
    fun merge(saved: ColourChoices): ColourChoices = values.entries.fold(saved) { choices, entry -> choices.with(entry.key, entry.value) }

    /**
     * The saved colours changed (a save, a preset, Reset, Make it readable ...): every live value is stale now, except the
     * one that is still being dragged.
     */
    fun onSavedChanged(): LiveColours = copy(values = values.filterKeys { it == dragging })
}
