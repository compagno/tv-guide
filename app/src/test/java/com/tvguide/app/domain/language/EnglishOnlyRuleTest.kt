package com.tvguide.app.domain.language

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Owner rule: English-language titles only. The expected answers are written out, not computed. */
class EnglishOnlyRuleTest {
    /** Written out on purpose: the six countries the owner named. */
    private val englishSpeakingCountries =
        listOf("United States", "United Kingdom", "Canada", "Australia", "Ireland", "New Zealand")

    // ---- series ----

    @Test
    fun `series in English is kept whatever the country`() {
        assertTrue(EnglishOnlyRule.keepSeries("English", "France"))
        assertTrue(EnglishOnlyRule.keepSeries("English", null))
    }

    @Test
    fun `series language is compared ignoring case`() {
        assertTrue(EnglishOnlyRule.keepSeries("english", null))
    }

    @Test
    fun `labels and countries tolerate extra spaces and different case`() {
        assertTrue(EnglishOnlyRule.keepSeries("  ENGLISH ", null))
        assertTrue(EnglishOnlyRule.keepSeries(null, "  united kingdom "))
        assertTrue(EnglishOnlyRule.keepMovie(setOf(" english"), "France"))
        assertTrue(EnglishOnlyRule.keepMovie(null, "NEW ZEALAND"))
    }

    @Test
    fun `series in another language is dropped even when produced in an English-speaking country`() {
        assertFalse(EnglishOnlyRule.keepSeries("Spanish", "United States"))
    }

    @Test
    fun `series without language is kept for every English-speaking country`() {
        englishSpeakingCountries.forEach { country ->
            assertTrue("$country should be kept", EnglishOnlyRule.keepSeries(null, country))
        }
    }

    @Test
    fun `series without language from another country is dropped`() {
        assertFalse(EnglishOnlyRule.keepSeries(null, "France"))
        assertFalse(EnglishOnlyRule.keepSeries(null, "Japan"))
    }

    @Test
    fun `series without language and without country is dropped`() {
        assertFalse(EnglishOnlyRule.keepSeries(null, null))
    }

    @Test
    fun `a co-production listing an English-speaking country among others counts as English-speaking`() {
        // Cinemeta writes several countries as one comma separated text.
        assertTrue(EnglishOnlyRule.keepSeries(null, "France, United Kingdom"))
        assertFalse(EnglishOnlyRule.keepSeries(null, "France, Germany"))
    }

    // ---- movies ----

    @Test
    fun `movie is kept when English is among its original languages`() {
        assertTrue(EnglishOnlyRule.keepMovie(setOf("French", "English"), "France"))
    }

    @Test
    fun `movie with other languages only is dropped even when produced in an English-speaking country`() {
        assertFalse(EnglishOnlyRule.keepMovie(setOf("Korean"), "United States"))
    }

    @Test
    fun `movie without Wikidata entry is kept for every English-speaking country`() {
        englishSpeakingCountries.forEach { country ->
            assertTrue("$country should be kept", EnglishOnlyRule.keepMovie(null, country))
        }
    }

    @Test
    fun `movie without Wikidata entry from another country or without country is dropped`() {
        assertFalse(EnglishOnlyRule.keepMovie(null, "Japan"))
        assertFalse(EnglishOnlyRule.keepMovie(null, null))
    }

    @Test
    fun `movie whose Wikidata entry lists no language falls back to the country`() {
        assertTrue(EnglishOnlyRule.keepMovie(emptySet(), "Canada"))
        assertFalse(EnglishOnlyRule.keepMovie(emptySet(), "Italy"))
    }
}
