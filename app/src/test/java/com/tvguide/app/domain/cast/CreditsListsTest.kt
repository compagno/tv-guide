package com.tvguide.app.domain.cast

import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Test

/** Order, captions and count line of the Cast page. */
class CreditsListsTest {
    private fun credit(name: String, year: Int?, role: String? = null, kind: TitleKind = TitleKind.TV) =
        Credit(title("id-$name", name, kind = kind, year = year), role)

    @Test
    fun `newest year first`() {
        val sorted = CreditsLists.newestFirst(listOf(credit("Old", 2005), credit("New", 2024), credit("Middle", 2015)))
        assertEquals(listOf("New", "Middle", "Old"), sorted.map { it.title.name })
    }

    @Test
    fun `unknown year comes last, even after very old titles`() {
        val sorted = CreditsLists.newestFirst(listOf(credit("Unknown", null), credit("Ancient", 1951), credit("Recent", 2023)))
        assertEquals(listOf("Recent", "Ancient", "Unknown"), sorted.map { it.title.name })
    }

    @Test
    fun `equal years sort by name ignoring case`() {
        val sorted = CreditsLists.newestFirst(listOf(credit("beta", 2020), credit("Alpha", 2020), credit("Gamma", 2020)))
        assertEquals(listOf("Alpha", "beta", "Gamma"), sorted.map { it.title.name })
    }

    @Test
    fun `several titles without a year sort by name`() {
        val sorted = CreditsLists.newestFirst(listOf(credit("Zed", null), credit("Abe", null)))
        assertEquals(listOf("Abe", "Zed"), sorted.map { it.title.name })
    }

    @Test
    fun `an empty list stays empty`() {
        assertEquals(emptyList<Credit>(), CreditsLists.newestFirst(emptyList()))
    }

    @Test
    fun `caption is year - role`() {
        assertEquals("2019 - Daenerys", CreditsLists.caption(credit("A", 2019, "Daenerys")))
    }

    @Test
    fun `caption without a role is only the year`() {
        assertEquals("2019", CreditsLists.caption(credit("A", 2019)))
    }

    @Test
    fun `caption without a year is only the role`() {
        assertEquals("Daenerys", CreditsLists.caption(credit("A", null, "Daenerys")))
    }

    @Test
    fun `caption with neither year nor role is empty`() {
        assertEquals("", CreditsLists.caption(credit("A", null)))
    }

    @Test
    fun `a blank role is treated as no role`() {
        assertEquals("2019", CreditsLists.caption(credit("A", 2019, "  ")))
    }

    @Test
    fun `count line names both sections`() {
        val credits = PersonCredits(
            tv = List(8) { credit("tv$it", 2000 + it) },
            movies = List(4) { credit("m$it", 2000 + it, kind = TitleKind.MOVIE) },
        )
        assertEquals("8 TV shows - 4 movies", CreditsLists.countLine(credits))
    }

    @Test
    fun `count line uses the singular for one`() {
        val credits = PersonCredits(tv = listOf(credit("tv", 2000)), movies = listOf(credit("m", 2000, kind = TitleKind.MOVIE)))
        assertEquals("1 TV show - 1 movie", CreditsLists.countLine(credits))
    }

    @Test
    fun `count line shows zero when a section is empty`() {
        val credits = PersonCredits(tv = emptyList(), movies = listOf(credit("m", 2000, kind = TitleKind.MOVIE)))
        assertEquals("0 TV shows - 1 movie", CreditsLists.countLine(credits))
    }

    @Test
    fun `count line says TV credits were not found when the person could not be confirmed on TVmaze`() {
        val credits = PersonCredits(tv = emptyList(), movies = listOf(credit("m", 2000, kind = TitleKind.MOVIE)), tvFound = false)
        assertEquals("Movies only, TV credits not found", CreditsLists.countLine(credits))
    }

    @Test
    fun `count line says not found even with zero movies`() {
        assertEquals("Movies only, TV credits not found", CreditsLists.countLine(PersonCredits(emptyList(), emptyList(), tvFound = false)))
    }

    @Test
    fun `count line with nothing at all`() {
        assertEquals("0 TV shows - 0 movies", CreditsLists.countLine(PersonCredits(emptyList(), emptyList())))
    }
}
