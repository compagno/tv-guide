package com.tvguide.app.domain.language

/**
 * The owner's "English-language titles only" rule.
 * Series: TVmaze language English; if missing, keep only when the production country is English-speaking.
 * Movies: English among the Wikidata original languages; with no language information, fall back to the country.
 * Texts are compared ignoring case and surrounding spaces.
 */
object EnglishOnlyRule {
    private const val ENGLISH = "english"

    /** The six countries the owner named, plus the short names data sources sometimes use. */
    private val englishSpeakingCountries = setOf(
        "united states", "united kingdom", "canada", "australia", "ireland", "new zealand",
        "usa", "uk",
    )

    /** Series: TVmaze language English; if missing, keep only when the country is English-speaking. */
    fun keepSeries(tvMazeLanguage: String?, country: String?): Boolean {
        if (tvMazeLanguage != null) return isEnglish(tvMazeLanguage)
        return isEnglishSpeakingCountry(country)
    }

    /**
     * Movies: [wikidataLanguages] = original languages from Wikidata, or null when Wikidata has no entry.
     * Keep when English is among them; with no language information fall back to the country.
     */
    fun keepMovie(wikidataLanguages: Set<String>?, country: String?): Boolean {
        if (wikidataLanguages.isNullOrEmpty()) return isEnglishSpeakingCountry(country)
        return wikidataLanguages.any { isEnglish(it) }
    }

    private fun isEnglish(language: String): Boolean = language.trim().lowercase() == ENGLISH

    /**
     * Cinemeta writes several countries as one comma separated text ("France, United Kingdom").
     * Assumption (owner to confirm): a co-production counts as English-speaking if ANY listed country is.
     */
    private fun isEnglishSpeakingCountry(country: String?): Boolean {
        if (country == null) return false
        return country.split(",").any { it.trim().lowercase() in englishSpeakingCountries }
    }
}
