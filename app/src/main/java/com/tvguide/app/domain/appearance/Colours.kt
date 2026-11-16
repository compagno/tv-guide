package com.tvguide.app.domain.appearance

/** Where a colour sits on the Colours page. */
enum class ColourGroup { HIGHLIGHTS, ALERTS, MORE }

/**
 * The colours the owner can change besides the accent and the background (Appearance > Colours). [original] is the value
 * the app always had, the same on every background.
 */
enum class ColourKind(val label: String, val usage: String, val group: ColourGroup, val original: Int) {
    LIKE("Like (heart)", "Like button, heart on posters and lists", ColourGroup.HIGHLIGHTS, 0xFFFF4D79.toInt()),
    NEW("NEW badge", "NEW badge on posters and episodes", ColourGroup.HIGHLIGHTS, 0xFFFFB020.toInt()),
    STAR("Rating star", "Star and rating number", ColourGroup.HIGHLIGHTS, 0xFFFFB020.toInt()),
    ERROR("Error", "Offline and failure messages", ColourGroup.ALERTS, 0xFFFF9A9A.toInt()),
    WARNING("Warning", "Mobile data and caution messages", ColourGroup.ALERTS, 0xFFFFE3A8.toInt()),
    INFO("Info", "Neutral notes, scan done", ColourGroup.MORE, 0xFFCFE8FF.toInt()),
    SUCCESS("Success", "Saved and finished messages", ColourGroup.MORE, 0xFF4CD6A0.toInt()),
}

/** The label on the NEW badge: Auto picks the original label or black / white by contrast. */
enum class NewLabelMode { AUTO, DARK, LIGHT }

/**
 * The owner's colour choices. A colour that was never changed (or was set back to its original value) is not stored, so
 * "absent" always means "original". Colours are always opaque.
 */
data class ColourChoices(
    val chosen: Map<ColourKind, Int> = emptyMap(),
    val newLabel: NewLabelMode = NewLabelMode.AUTO,
) {
    /** The colour in use for [kind]: the chosen one, or the original. */
    fun colour(kind: ColourKind): Int = chosen[kind] ?: kind.original

    /** True when [kind] differs from the original. For NEW a label other than Auto also counts. */
    fun isChanged(kind: ColourKind): Boolean =
        colour(kind) != kind.original || (kind == ColourKind.NEW && newLabel != NewLabelMode.AUTO)

    /** How many colours differ from the original. */
    val changedCount: Int get() = ColourKind.entries.count { isChanged(it) }

    /** [kind] set to [argb] (made opaque). Setting the original value is the same as [reset]. */
    fun with(kind: ColourKind, argb: Int): ColourChoices {
        val opaque = argb or OPAQUE
        // The original is never stored: "absent" always means "original".
        return copy(chosen = if (opaque == kind.original) chosen - kind else chosen + (kind to opaque))
    }

    /** [kind] back to its original. Resetting NEW also puts the label back to Auto. */
    fun reset(kind: ColourKind): ColourChoices =
        copy(chosen = chosen - kind, newLabel = if (kind == ColourKind.NEW) NewLabelMode.AUTO else newLabel)

    /** Another label for the NEW badge. */
    fun withNewLabel(mode: NewLabelMode): ColourChoices = copy(newLabel = mode)

    /** "Original - Like, NEW, star, alerts" or "3 changed - Like, NEW, star, alerts" (the Colours row of the Appearance page). */
    val summary: String get() = (if (changedCount == 0) "Original" else "$changedCount changed") + " - Like, NEW, star, alerts"

    private companion object {
        const val OPAQUE = 0xFF000000.toInt()
    }
}
