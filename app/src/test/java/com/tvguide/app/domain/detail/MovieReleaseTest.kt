package com.tvguide.app.domain.detail

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** A movie is a "new release" for 30 days after a full release date. A year alone never counts. */
class MovieReleaseTest {
    private val today = LocalDate.of(2026, 11, 5)

    @Test
    fun `released today or up to 30 days ago is new`() {
        assertTrue(MovieRelease.isNew("2026-11-05", today))
        assertTrue(MovieRelease.isNew("2026-10-06", today)) // 30 days ago
    }

    @Test
    fun `released 31 days ago is not new`() {
        assertFalse(MovieRelease.isNew("2026-10-05", today))
    }

    @Test
    fun `a future release date is not new yet`() {
        assertFalse(MovieRelease.isNew("2026-11-06", today))
    }

    @Test
    fun `a year alone never counts, even the current year`() {
        assertFalse(MovieRelease.isNew("2026", today))
    }

    @Test
    fun `missing or unreadable dates are not new`() {
        assertFalse(MovieRelease.isNew(null, today))
        assertFalse(MovieRelease.isNew("soon", today))
    }
}
