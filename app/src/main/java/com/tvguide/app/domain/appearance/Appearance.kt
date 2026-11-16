package com.tvguide.app.domain.appearance

/** The accent colours the owner can pick (Settings > Appearance). The colour values live in `ui/theme`. */
enum class AccentChoice(val label: String) {
    VIOLET("Violet"),
    BLUE("Blue"),
    TEAL("Teal"),
    GREEN("Green"),
    MAGENTA("Magenta"),
    SILVER("Silver"),
}

/** The page background styles: the blue-grey dark one (default) or pure black for OLED screens. */
enum class BackgroundChoice(val label: String) {
    DARK("Dark"),
    AMOLED("AMOLED black"),
}

/** The owner's theme choice. The defaults are what the app looked like before themes existed. */
data class Appearance(
    val accent: AccentChoice = AccentChoice.VIOLET,
    val background: BackgroundChoice = BackgroundChoice.DARK,
) {
    /** Short text for the Settings row, for example "Violet - Dark". */
    val summary: String get() = "${accent.label} - ${background.label}"

    companion object {
        val DEFAULT = Appearance()
    }
}
