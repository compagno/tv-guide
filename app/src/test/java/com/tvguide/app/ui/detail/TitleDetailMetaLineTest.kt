package com.tvguide.app.ui.detail

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tvguide.app.domain.detail.DetailsState
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The detail meta line (approved design docs/designs/detail-disliked-liked-row, part 1): year, star + rating,
 * runtime and service pill sit on ONE vertical centre line, and the star is the core Star icon (not the text glyph).
 * Contract for the implementation: each item is wrapped in a box tagged `meta-year`, `meta-rating`, `meta-runtime`
 * or `meta-service`; the star icon inside the rating box is tagged `meta-star` (16dp).
 */
@RunWith(RobolectricTestRunner::class)
abstract class TitleDetailMetaLineTestBase {
    @get:Rule
    val compose = createComposeRule()

    private fun show(title: Title, runtime: Int? = 150) {
        val details = TitleDetails(title, "Overview.", runtime)
        val state = TitleDetailUiState(
            ref = TitleRef(title.id, title.kind), title = title, load = DetailsState.Loaded(details), details = details,
        )
        compose.setContent { TvGuideTheme { TitleDetailContent(state, TitleDetailActions()) } }
    }

    private val full = title("tt1", "Shogun", service = Service.APPLE_TV_PLUS, genres = listOf("Drama"), rating = 8.7, year = 2024)

    private fun centreY(tag: String): Float {
        val bounds = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        return (bounds.top + bounds.bottom) / 2f
    }

    @Test
    fun `year, rating, runtime and service pill share one vertical centre`() {
        show(full)
        val centres = listOf("meta-year", "meta-rating", "meta-runtime", "meta-service").map(::centreY)
        centres.forEach { assertEquals("centres were $centres", centres.first(), it, 1f) }
    }

    @Test
    fun `the text of every item is centred on the same line too, not only its box`() {
        show(full)
        val line = centreY("meta-year")
        listOf("2024", "8.7", "2h 30m", "Apple TV+").forEach { text ->
            val bounds = compose.onAllNodesWithText(text).onFirst().fetchSemanticsNode().boundsInRoot
            assertEquals("text $text", line, (bounds.top + bounds.bottom) / 2f, 2f)
        }
    }

    @Test
    fun `a title with no year and only a service pill still draws the pill`() {
        show(title("tt4", "Pill only", service = Service.HULU), runtime = null)
        compose.onAllNodes(hasTestTag("meta-year")).assertCountEquals(0)
        compose.onAllNodes(hasTestTag("meta-rating")).assertCountEquals(0)
        compose.onNodeWithTag("meta-service").assertExists()
    }

    @Test
    fun `a title with no year keeps rating and pill on one centre`() {
        show(title("tt5", "No year", service = Service.HULU, rating = 7.1), runtime = null)
        assertEquals(centreY("meta-rating"), centreY("meta-service"), 1f)
    }

    @Test
    fun `the star icon is centred on the same line as the year`() {
        show(full)
        assertEquals(centreY("meta-year"), centreY("meta-star"), 1f)
    }

    @Test
    fun `with only year and rating they still share one centre and no pill is drawn`() {
        show(title("tt2", "Silo", rating = 8.4, year = 2023), runtime = null)
        assertEquals(centreY("meta-year"), centreY("meta-rating"), 1f)
        compose.onAllNodes(hasTestTag("meta-service")).assertCountEquals(0)
        compose.onAllNodes(hasTestTag("meta-runtime")).assertCountEquals(0)
    }

    @Test
    fun `the rating is drawn with the Star icon and no text glyph`() {
        show(full)
        compose.onNodeWithTag("meta-star").assertWidthIsEqualTo(16.dp).assertHeightIsEqualTo(16.dp)
        compose.onAllNodesWithText("★", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("8.7").assertCountEquals(1)
    }

    @Test
    fun `the rating number is bold`() {
        show(full)
        val results = mutableListOf<TextLayoutResult>()
        compose.onAllNodesWithText("8.7").fetchSemanticsNodes().single()
            .config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        assertEquals(FontWeight.Bold, results.single().layoutInput.style.fontWeight)
    }

    @Test
    fun `a title without a rating has no star at all`() {
        show(title("tt3", "Unrated", year = 2020))
        compose.onAllNodes(hasTestTag("meta-star")).assertCountEquals(0)
        compose.onAllNodes(hasTestTag("meta-rating")).assertCountEquals(0)
    }

    @Test
    fun `the genre chips are still listed`() {
        show(full)
        compose.onAllNodesWithText("Drama").assertCountEquals(1)
    }
}

/** Phone portrait. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class TitleDetailMetaLinePortraitTest : TitleDetailMetaLineTestBase()

/** Phone landscape (two panes). */
@Config(sdk = [34], qualifiers = "w891dp-h411dp-land")
class TitleDetailMetaLineLandscapeTest : TitleDetailMetaLineTestBase()

/** Small phone. */
@Config(sdk = [34], qualifiers = "w360dp-h640dp-port")
class TitleDetailMetaLineSmallPhoneTest : TitleDetailMetaLineTestBase()

/** Tablet landscape. */
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class TitleDetailMetaLineTabletTest : TitleDetailMetaLineTestBase()
