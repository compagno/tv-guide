package com.tvguide.app.ui.detail

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.tvguide.app.domain.cast.PersonRef
import com.tvguide.app.domain.detail.CastMember
import com.tvguide.app.domain.detail.DetailsState
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.theme.TvGuideTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Cast members on the detail screen open the Cast page (design: cast-filmography). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class TitleDetailCastTapTest {
    @get:Rule
    val compose = createComposeRule()

    private val silo = title("tt1", "Silo", genres = listOf("Drama"), year = 2023)
    private val cast = listOf(
        CastMember("Rebecca Ferguson", "Juliette", "https://x/rf.jpg", tvMazeId = 77L),
        CastMember("Name Only", "Walker", null),
    )

    private fun show(opened: MutableList<PersonRef>) {
        val details = TitleDetails(silo, "Overview", 55, cast = cast)
        val state = TitleDetailUiState(
            ref = TitleRef("tt1", TitleKind.TV), title = silo, load = DetailsState.Loaded(details), details = details,
        )
        compose.setContent { TvGuideTheme { TitleDetailContent(state, TitleDetailActions(onOpenCast = { opened += it })) } }
    }

    private fun tap(name: String) {
        compose.onNodeWithTag(BODY_TAG).performScrollToNode(hasText(name))
        compose.onAllNodesWithText(name)[0].performClick()
    }

    @Test
    fun `tapping a cast member with a TVmaze id opens that person with the id and photo`() {
        val opened = mutableListOf<PersonRef>()
        show(opened)
        tap("Rebecca Ferguson")
        assertEquals(listOf(PersonRef("Rebecca Ferguson", tvMazeId = 77L, photoUrl = "https://x/rf.jpg")), opened)
    }

    @Test
    fun `tapping a name only cast member opens that person by name`() {
        val opened = mutableListOf<PersonRef>()
        show(opened)
        tap("Name Only")
        assertEquals(listOf(PersonRef("Name Only", tvMazeId = null, photoUrl = null)), opened)
    }
}
