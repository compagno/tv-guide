package com.tvguide.app.domain.appearance

/** The accent colours the owner can pick (Settings > Appearance). Presets and "Custom"; colour values live in `ui/theme`. */
enum class AccentChoice(val label: String) {
    VIOLET("Violet"),
    BLUE("Blue"),
    TEAL("Teal"),
    GREEN("Green"),
    MAGENTA("Magenta"),
    SILVER("Silver"),

    /** The owner's own colour, kept in [Appearance.customColor]. */
    CUSTOM("Custom"),
}

/** The page background styles. Dark is the default; Light is for daylight. */
enum class BackgroundChoice(val label: String, val description: String) {
    DARK("Dark", "Default, blue-grey"),
    AMOLED("AMOLED black", "Pure black, saves battery"),
    MIDNIGHT("Midnight", "Deep navy blue"),
    FOREST("Forest", "Dark green tint"),
    PLUM("Plum", "Dark purple tint"),
    LIGHT("Light", "Bright, for daylight"),
}

/**
 * The owner's theme choice. The defaults are what the app looked like before themes existed.
 * [customColor] is the colour as CHOSEN (opaque ARGB); it is only used while [accent] is [AccentChoice.CUSTOM], and the
 * screen may show a slightly adjusted version of it so text stays readable.
 */
data class Appearance(
    val accent: AccentChoice = AccentChoice.VIOLET,
    val background: BackgroundChoice = BackgroundChoice.DARK,
    val customColor: Int = DEFAULT_CUSTOM_COLOR,
    /** Like, NEW, star and alert colours (Appearance > Colours). */
    val colours: ColourChoices = ColourChoices(),
) {
    /** Short text for the Settings row, for example "Violet - Dark" or "Custom - Midnight" (never the hex code). */
    val summary: String get() = "${accent.label} - ${background.label}"

    companion object {
        /** The colour the Custom panel starts with: #3A7BFF. */
        const val DEFAULT_CUSTOM_COLOR: Int = 0xFF3A7BFF.toInt()

        val DEFAULT = Appearance()
    }
}

/** Reads and writes colours as the text the owner types: six hex digits with or without a leading "#". */
object HexColor {
    /** The opaque ARGB colour for [text], or null when it is not exactly six hex digits (after trimming spaces). */
    fun parse(text: String): Int? {
        val digits = text.trim().removePrefix("#")
        if (digits.length != DIGITS || !digits.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        return OPAQUE or digits.toInt(HEX_RADIX)
    }

    /** "#RRGGBB" in capital letters. The alpha channel is ignored. */
    fun format(argb: Int): String = "#" + "%06X".format(argb and RGB_MASK)

    private const val DIGITS = 6
    private const val HEX_RADIX = 16
    private const val RGB_MASK = 0xFFFFFF
    private const val OPAQUE = 0xFF000000.toInt()
}
