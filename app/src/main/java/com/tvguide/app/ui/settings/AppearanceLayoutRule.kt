package com.tvguide.app.ui.settings

/** How the Appearance and Colours pages are laid out (design: appearance-v3, "Landscape"). */
data class AppearanceLayout(
    /** Preview on the left and options on the right, each pane scrolling on its own. */
    val twoPanes: Boolean,
    /** A short screen (under 500dp tall): the preview is compact (44dp hero strip, no mini navigation bar). */
    val compactPreview: Boolean,
    /** Share of the width the preview pane gets when [twoPanes] (see [AppearanceLayoutRule.of]). */
    val previewFraction: Float,
)

/** The rule that picks the [AppearanceLayout]. */
object AppearanceLayoutRule {
    /** From this width the page uses two panes even in portrait. */
    const val TWO_PANES_MIN_WIDTH_DP = 700f

    /** A screen shorter than this gets the compact preview. */
    const val COMPACT_MAX_HEIGHT_DP = 500f

    /** From this width the screen counts as a tablet for the pane split. */
    const val TABLET_MIN_WIDTH_DP = 900f

    /** The preview pane gets 44% by default, 40% from [TABLET_MIN_WIDTH_DP] wide and 42% on a short screen (short wins over wide). */
    private const val DEFAULT_FRACTION = 0.44f
    private const val TABLET_FRACTION = 0.40f
    private const val SHORT_FRACTION = 0.42f

    /**
     * The layout for a screen of [widthDp] x [heightDp]. Two panes from [TWO_PANES_MIN_WIDTH_DP] wide or in any landscape
     * (wider than tall); a compact preview under [COMPACT_MAX_HEIGHT_DP] tall; the preview pane takes 44%, 40% from
     * [TABLET_MIN_WIDTH_DP] wide and 42% on a short screen (short wins over wide).
     */
    fun of(widthDp: Float, heightDp: Float): AppearanceLayout {
        val landscape = widthDp > heightDp
        val short = heightDp < COMPACT_MAX_HEIGHT_DP
        val fraction = when {
            short -> SHORT_FRACTION
            widthDp >= TABLET_MIN_WIDTH_DP -> TABLET_FRACTION
            else -> DEFAULT_FRACTION
        }
        return AppearanceLayout(twoPanes = widthDp >= TWO_PANES_MIN_WIDTH_DP || landscape, compactPreview = short, previewFraction = fraction)
    }
}
