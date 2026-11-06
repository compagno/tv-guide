package com.tvguide.app.ui.components

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.tvguide.app.domain.model.Filters
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The main filters panel has a "Show disliked" option, off by default, for both sections. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FilterPanelShowDislikedTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(kind: TitleKind = TitleKind.TV, filters: Filters = Filters.NONE, onToggle: () -> Unit = {}) {
        compose.setContent {
            TvGuideTheme {
                FilterPanel(
                    visible = true, kind = kind, filters = filters,
                    onToggleService = {}, onToggleGenre = {}, onClear = {}, onToggleShowDisliked = onToggle,
                )
            }
        }
    }

    @Test
    fun `the option has its own section title like the other groups`() {
        show()
        compose.onNodeWithText("DISLIKED TITLES").assertExists()
        compose.onNodeWithText("GENRE").assertExists()
    }

    @Test
    fun `the option is shown and off by default`() {
        show()
        compose.onNodeWithText("Show disliked").assertIsNotSelected()
    }

    @Test
    fun `the option shows as on when the filter is on`() {
        show(filters = Filters(showDisliked = true))
        compose.onNodeWithText("Show disliked").assertIsSelected()
    }

    @Test
    fun `tapping the option asks to toggle it`() {
        var taps = 0
        show(onToggle = { taps++ })
        compose.onNodeWithText("Show disliked").performClick()
        assertEquals(1, taps)
    }

    @Test
    fun `movies have the option too even though they have no service filter`() {
        show(kind = TitleKind.MOVIE)
        compose.onNodeWithText("Show disliked").assertIsNotSelected()
    }
}
