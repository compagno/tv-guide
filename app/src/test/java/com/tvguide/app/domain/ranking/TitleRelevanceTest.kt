package com.tvguide.app.domain.ranking

import com.tvguide.app.testutil.title
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TitleRelevanceTest {
    private val today = LocalDate.of(2026, 11, 5)

    @Test
    fun `ended shows are not relevant and running or unaired ones are`() {
        assertFalse(TitleRelevance.isRelevant(title("a", isEnded = true), today))
        assertTrue(TitleRelevance.isRelevant(title("b", isEnded = false), today))
    }

    @Test
    fun `a show that premiered today or earlier is relevant`() {
        assertTrue(TitleRelevance.isRelevant(title("a", premiered = "2026-11-05"), today))
        assertTrue(TitleRelevance.isRelevant(title("b", premiered = "2026-11-04"), today))
    }

    @Test
    fun `a show that has not premiered yet is not relevant`() {
        assertFalse(TitleRelevance.isRelevant(title("a", premiered = "2026-11-06"), today))
        assertFalse(TitleRelevance.isRelevant(title("b", premiered = "2027-01-22"), today))
    }

    @Test
    fun `a show without a premiere date is not relevant`() {
        assertFalse(TitleRelevance.isRelevant(title("a", premiered = null), today))
    }
}
