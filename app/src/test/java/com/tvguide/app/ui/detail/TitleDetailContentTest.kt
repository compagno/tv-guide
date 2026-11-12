package com.tvguide.app.ui.detail

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import com.tvguide.app.domain.detail.AiredEpisodeTile
import com.tvguide.app.domain.detail.CastMember
import com.tvguide.app.domain.detail.DetailsState
import com.tvguide.app.domain.detail.EpisodeFreshness
import com.tvguide.app.domain.detail.EpisodeTiles
import com.tvguide.app.domain.detail.SavedTitleDetails
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.detail.UpcomingEpisodeTile
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.Title
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.theme.TvGuideTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

/**
 * Compose tests of the detail screen body for the states of the approved design (docs/designs/title-detail),
 * run on four screen sizes (see the subclasses). Texts are copied from the approved mockup.
 * Sections are looked up with assertExists (not assertIsDisplayed) because the page scrolls.
 */
@RunWith(RobolectricTestRunner::class)
abstract class TitleDetailContentTestBase {
    @get:Rule
    val compose = createComposeRule()

    private val silo = title(
        "tt1", "Silo", service = Service.APPLE_TV_PLUS, genres = listOf("Drama", "Sci-Fi"),
        rating = 8.4, year = 2023, popularity = 80,
    )
    private val shortOverview = "Life underground."
    private val longOverview = "A group of strangers is pulled into a mystery. ".repeat(10) // well over 200 characters

    private fun detailsOf(
        title: Title = silo,
        overview: String? = shortOverview,
        runtime: Int? = 55,
        cast: List<CastMember> = emptyList(),
        trailerUrl: String? = null,
    ) = TitleDetails(title, overview, runtime, cast = cast, trailerUrl = trailerUrl)

    private val newEpisodeTiles = EpisodeTiles(
        lastAired = AiredEpisodeTile(EpisodeRef(3, 4), "Cold Open", LocalDate.of(2026, 11, 2), EpisodeFreshness.NEW),
        next = UpcomingEpisodeTile(EpisodeRef(3, 5), "Fault Lines", LocalDate.of(2026, 11, 12)),
    )

    private fun stateOf(
        details: TitleDetails? = detailsOf(),
        load: DetailsState = details?.let { DetailsState.Loaded(it) } ?: DetailsState.Loading(null),
        title: Title? = details?.title ?: silo,
        kind: TitleKind = title?.kind ?: TitleKind.TV,
        tiles: EpisodeTiles? = null,
        badge: DetailBadge? = null,
        similar: List<Title> = emptyList(),
        likedIds: Set<String> = emptySet(),
        dislikedIds: Set<String> = emptySet(),
        watchLaterIds: Set<String> = emptySet(),
        overviewExpanded: Boolean = false,
        onWifi: Boolean = true,
        lastAiredWatched: Boolean = false,
    ) = TitleDetailUiState(
        ref = TitleRef(title?.id ?: "tt1", kind), title = title, load = load, details = details, episodeTiles = tiles,
        badge = badge, similar = similar, likedIds = likedIds, dislikedIds = dislikedIds, watchLaterIds = watchLaterIds,
        overviewExpanded = overviewExpanded, onWifi = onWifi, lastAiredWatched = lastAiredWatched,
    )

    private fun show(state: TitleDetailUiState, actions: TitleDetailActions = TitleDetailActions()) {
        compose.setContent { TvGuideTheme { TitleDetailContent(state, actions) } }
    }

    /** The page scrolls, so a card far down must be scrolled into view before it can be tapped. */
    private fun scrollBodyTo(text: String) {
        compose.onNodeWithTag(BODY_TAG).performScrollToNode(hasText(text, substring = true))
    }

    private fun assertTextExists(text: String) = compose.onAllNodesWithText(text, substring = true).onFirst().assertExists()

    /** Whole-text match: "Like" must not be satisfied by "Liked" and so on. */
    private fun assertLabelExists(text: String) = compose.onAllNodesWithText(text, substring = false).onFirst().assertExists()

    private fun assertLabelMissing(text: String) = compose.onAllNodesWithText(text, substring = false).assertCountEquals(0)

    private fun assertTextMissing(text: String) =
        compose.onAllNodesWithText(text, substring = true).assertCountEquals(0)

    // ---- full TV show ----

    @Test
    fun `a full show lists title, kicker, facts, service, overview and genres`() {
        show(stateOf(tiles = newEpisodeTiles))
        assertTextExists("Silo")
        assertTextExists("TV show · Ongoing")
        assertTextExists("2023")
        assertTextExists("8.4")
        assertTextExists("55 min")
        assertTextExists("Apple TV+")
        assertTextExists("Overview")
        assertTextExists(shortOverview)
        assertTextExists("Drama")
        assertTextExists("Sci-Fi")
        assertTextExists("Where to watch")
    }

    // ---- neutral wording and dates with year (lists-and-polish parts 8 and 9) ----

    @Test
    fun `a known service is named with a neutral Streaming service note and no data provider`() {
        show(stateOf())
        assertTextExists("Apple TV+")
        assertTextExists("Streaming service")
        assertTextMissing("TVmaze")
        assertTextMissing("Cinemeta")
    }

    @Test
    fun `a last aired date from an earlier year shows the year`() {
        val tiles = EpisodeTiles(
            AiredEpisodeTile(EpisodeRef(5, 3), "Dead Man's Hand", LocalDate.of(2026, 3, 12), EpisodeFreshness.OLD), null,
        )
        show(stateOf(tiles = tiles))
        assertTextExists("Dead Man's Hand · 12 Mar 2026")
    }

    @Test
    fun `the coming soon tile has the weekday and the year`() {
        val tiles = EpisodeTiles(
            AiredEpisodeTile(EpisodeRef(5, 3), null, LocalDate.of(2026, 3, 12), EpisodeFreshness.OLD),
            UpcomingEpisodeTile(EpisodeRef(5, 4), "Ghost Town", LocalDate.of(2026, 11, 14)),
        )
        show(stateOf(tiles = tiles))
        assertTextExists("Ghost Town · Sat 14 Nov 2026")
    }

    @Test
    fun `an ended show says Ended`() {
        show(stateOf(details = detailsOf(silo.copy(isEnded = true))))
        assertTextExists("TV show · Ended")
    }

    @Test
    fun `last aired and coming soon tiles show episode, name and day`() {
        show(stateOf(tiles = newEpisodeTiles, badge = DetailBadge.NEW_EPISODE))
        assertTextExists("Last aired")
        assertTextExists("Season 3, Episode 4")
        assertTextExists("Cold Open")
        assertTextExists("2 Nov 2026")
        assertTextMissing("Mon 2 Nov")
        assertTextExists("Coming soon")
        assertTextExists("Season 3, Episode 5")
        assertTextExists("Fault Lines")
        assertTextExists("Thu 12 Nov 2026")
        assertTextExists("NEW EPISODE")
    }

    @Test
    fun `a recent episode shows the recent badge and the no upcoming message`() {
        val tiles = EpisodeTiles(
            AiredEpisodeTile(EpisodeRef(3, 5), null, LocalDate.of(2026, 10, 20), EpisodeFreshness.RECENT), null,
        )
        show(stateOf(tiles = tiles, badge = DetailBadge.RECENT_EPISODE))
        assertTextExists("RECENT S3 E5")
        assertTextExists("No upcoming episode with a known date")
    }

    @Test
    fun `an ended show with tiles says the show has ended instead of an upcoming message`() {
        val tiles = EpisodeTiles(
            AiredEpisodeTile(EpisodeRef(4, 8), null, LocalDate.of(2025, 1, 5), EpisodeFreshness.OLD), null,
        )
        show(stateOf(details = detailsOf(silo.copy(isEnded = true)), tiles = tiles))
        assertTextExists("Show has ended")
        assertTextMissing("No upcoming episode")
    }

    // ---- missing data ----

    @Test
    fun `a show with only a title omits empty fields and shows the placeholders`() {
        val bare = title("tt1", "Bare show", premiered = null)
        show(stateOf(details = detailsOf(bare, overview = null, runtime = null)))
        assertTextExists("Bare show")
        assertTextExists("No description available yet.")
        assertTextExists("Unknown service")
        assertTextMissing("Streaming service")
        assertTextMissing("TVmaze")
        assertTextMissing("does not list")
        assertTextMissing("no streaming-service information")
        assertTextExists("No episode information yet")
        assertTextMissing("N/A")
        assertTextMissing(" min")
        assertTextMissing("Last aired")
        assertTextMissing("Cast")
        assertTextMissing("Trailer")
        assertTextMissing("Similar")
    }

    // ---- mark the new episode as watched (design docs/designs/mark-episode-watched) ----

    private fun tilesWith(freshness: EpisodeFreshness) = EpisodeTiles(
        lastAired = AiredEpisodeTile(EpisodeRef(3, 4), "Cold Open", LocalDate.of(2026, 11, 2), freshness),
        next = null,
    )

    /** The tile texts are merged into one node, so the kicker is matched as a part of the text, the button by its click action. */
    private fun markControl(label: String) = hasText(label, substring = false) and hasClickAction()

    @Test
    fun `an unwatched new episode offers Mark watched and its kicker has no Watched`() {
        show(stateOf(tiles = newEpisodeTiles, badge = DetailBadge.NEW_EPISODE))
        compose.onNode(markControl("Mark watched")).assertExists()
        assertTextExists("Last aired \u00b7 NEW")
        assertTextMissing("NEW \u00b7 Watched")
    }

    @Test
    fun `a watched new episode says Watched on the button and in the kicker`() {
        show(stateOf(tiles = newEpisodeTiles, badge = DetailBadge.NEW_EPISODE, lastAiredWatched = true))
        compose.onNode(markControl("Watched")).assertExists()
        assertTextExists("Last aired \u00b7 NEW \u00b7 Watched")
        assertTextMissing("Mark watched")
    }

    @Test
    fun `tapping Mark watched asks the screen to toggle once`() {
        var toggles = 0
        show(
            stateOf(tiles = newEpisodeTiles, badge = DetailBadge.NEW_EPISODE),
            TitleDetailActions(onToggleLastAiredWatched = { toggles++ }),
        )
        compose.onNode(markControl("Mark watched")).performClick()
        assertEquals(1, toggles)
    }

    @Test
    fun `tapping Watched again asks the screen to toggle so the mark can be removed`() {
        var toggles = 0
        show(
            stateOf(tiles = newEpisodeTiles, badge = DetailBadge.NEW_EPISODE, lastAiredWatched = true),
            TitleDetailActions(onToggleLastAiredWatched = { toggles++ }),
        )
        compose.onNode(markControl("Watched")).performClick()
        assertEquals(1, toggles)
    }

    @Test
    fun `a recent episode has no watched control`() {
        show(stateOf(tiles = tilesWith(EpisodeFreshness.RECENT), badge = DetailBadge.RECENT_EPISODE))
        assertTextExists("Last aired \u00b7 RECENT")
        assertTextMissing("Mark watched")
        assertTextMissing("Watched")
    }

    @Test
    fun `an old episode has no watched control`() {
        show(stateOf(tiles = tilesWith(EpisodeFreshness.OLD)))
        assertTextExists("Last aired")
        assertTextMissing("Mark watched")
    }

    @Test
    fun `a stale watched flag on a recent episode shows nothing`() {
        // The ViewModel never sets the flag for a non-new episode, but the tile must not trust it either.
        show(stateOf(tiles = tilesWith(EpisodeFreshness.RECENT), lastAiredWatched = true))
        assertTextMissing("Watched")
    }

    @Test
    fun `only the Last aired tile has a watched control, not Coming soon`() {
        show(stateOf(tiles = newEpisodeTiles, badge = DetailBadge.NEW_EPISODE))
        assertTextExists("Coming soon")
        compose.onAllNodes(markControl("Mark watched")).assertCountEquals(1)
    }

    // ---- movie ----

    @Test
    fun `a new movie shows the badge, a release tile and an unknown service`() {
        val movie = title("tt5", "New film", kind = TitleKind.MOVIE, year = 2026, premiered = "2026-10-25")
        show(stateOf(details = detailsOf(movie), badge = DetailBadge.NEW_RELEASE))
        assertTextExists("Movie")
        assertTextExists("NEW RELEASE")
        assertTextExists("Release")
        assertTextExists("Unknown service")
        assertTextMissing("Streaming service")
        assertTextMissing("TVmaze")
        assertTextMissing("does not list")
        assertTextMissing("no streaming-service information")
        assertTextMissing("Last aired")
    }

    @Test
    fun `a movie with only a year says that the exact date is unknown`() {
        val movie = title("tt6", "Old film", kind = TitleKind.MOVIE, year = 1994, premiered = null)
        show(stateOf(details = detailsOf(movie)))
        assertTextExists("Released 1994")
        assertTextExists("Only the year is known")
        assertTextMissing("NEW RELEASE")
    }

    // ---- overview ----

    @Test
    fun `a long overview offers More and tapping it asks to expand`() {
        var toggled = 0
        show(stateOf(details = detailsOf(overview = longOverview)), TitleDetailActions(onToggleOverview = { toggled++ }))
        compose.onNodeWithText("More").performClick()
        assertEquals(1, toggled)
    }

    @Test
    fun `an expanded overview offers Less`() {
        show(stateOf(details = detailsOf(overview = longOverview), overviewExpanded = true))
        assertTextExists("Less")
    }

    @Test
    fun `a short overview has no More button`() {
        show(stateOf())
        assertTextMissing("More")
    }

    // ---- buttons ----

    @Test
    fun `buttons offer to add when the title is on no list and ask to toggle`() {
        val favourites = mutableListOf<Title>()
        val later = mutableListOf<Title>()
        show(stateOf(), TitleDetailActions(onToggleLike = { favourites += it }, onToggleWatchLater = { later += it }))

        compose.onNodeWithText("Like").performClick()
        compose.onNodeWithText("Watch later").performClick()

        assertEquals(listOf(silo), favourites)
        assertEquals(listOf(silo), later)
    }

    @Test
    fun `buttons show the saved state and are independent`() {
        show(stateOf(likedIds = setOf("tt1"), watchLaterIds = setOf("tt1")))
        assertLabelExists("Liked")
        assertLabelExists("Saved for later")
        assertLabelMissing("Like")
        assertLabelMissing("Watch later")
    }

    @Test
    fun `only the like is saved`() {
        show(stateOf(likedIds = setOf("tt1")))
        assertLabelExists("Liked")
        assertLabelExists("Watch later")
        assertLabelMissing("Saved for later")
        assertLabelMissing("Like")
    }

    @Test
    fun `the Dislike button asks to toggle the dislike and not the like`() {
        val liked = mutableListOf<Title>()
        val disliked = mutableListOf<Title>()
        show(stateOf(), TitleDetailActions(onToggleLike = { liked += it }, onToggleDislike = { disliked += it }))

        compose.onNodeWithText("Dislike").performClick()

        assertEquals(listOf(silo), disliked)
        assertEquals(emptyList<Title>(), liked)
    }

    @Test
    fun `a disliked title says Disliked and plain Like`() {
        val liked = mutableListOf<Title>()
        val disliked = mutableListOf<Title>()
        show(stateOf(dislikedIds = setOf("tt1")), TitleDetailActions(onToggleLike = { liked += it }, onToggleDislike = { disliked += it }))

        assertLabelExists("Disliked")
        assertLabelExists("Like")
        assertLabelMissing("Move to Liked")

        compose.onNodeWithText("Like").performClick()
        compose.onNodeWithText("Disliked").performClick() // tapping the active Disliked button removes the dislike

        assertEquals(listOf(silo), liked)
        assertEquals(listOf(silo), disliked)
    }

    @Test
    fun `the thumbs on a Similar card are marked when that title is disliked`() {
        val other = Title(id = "tt2", kind = TitleKind.TV, name = "Severance", service = null, genres = listOf("Drama"), imageUrl = null,
            year = null, rating = null, popularity = null, premiered = "2020-01-01", isEnded = false)
        show(stateOf(similar = listOf(other), dislikedIds = setOf("tt2")))
        scrollBodyTo("Severance")
        compose.onNodeWithContentDescription("Like Severance").assertExists()
        compose.onAllNodesWithContentDescription("Dislike", substring = true).assertCountEquals(0)
    }

    @Test
    fun `the back arrow goes back`() {
        var backs = 0
        show(stateOf(), TitleDetailActions(onBack = { backs++ }))
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }

    // ---- data states ----

    @Test
    fun `an offline saved copy shows the offline note`() {
        val details = detailsOf()
        show(stateOf(details = details, load = DetailsState.Loaded(details, offlineSavedAt = Instant.parse("2026-11-02T10:00:00Z"))))
        assertTextExists("Offline")
        assertTextExists("showing details saved")
        assertTextExists("Silo")
    }

    @Test
    fun `a fresh copy has no offline note`() {
        show(stateOf())
        assertTextMissing("Offline")
    }

    @Test
    fun `loading shows the known title and a loading indicator`() {
        show(stateOf(details = null, load = DetailsState.Loading(null), title = silo))
        assertTextExists("Silo")
        compose.onNodeWithContentDescription("Loading details").assertExists()
    }

    @Test
    fun `an error without a saved copy offers Retry`() {
        var retries = 0
        show(stateOf(details = null, load = DetailsState.Failed(null), title = silo), TitleDetailActions(onRetry = { retries++ }))
        assertTextExists("Couldn't load this show")
        compose.onNodeWithText("Retry").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun `an error on a movie says movie`() {
        val movie = title("tt5", "Film", kind = TitleKind.MOVIE)
        show(stateOf(details = null, load = DetailsState.Failed(null), title = movie))
        assertTextExists("Couldn't load this movie")
    }

    @Test
    fun `an error with a saved copy keeps the copy on screen and still offers Retry`() {
        val details = detailsOf()
        val saved = SavedTitleDetails(details, Instant.parse("2026-11-02T10:00:00Z"))
        show(stateOf(details = details, load = DetailsState.Failed(saved)))
        assertTextExists(shortOverview)
        compose.onNodeWithText("Retry").assertExists()
    }

    @Test
    fun `off Wi-Fi without a copy asks for a one-time mobile data load`() {
        var loads = 0
        show(stateOf(details = null, load = DetailsState.NeedsMobileData), TitleDetailActions(onLoadWithMobileData = { loads++ }))
        assertTextExists("Connect to Wi-Fi to load details")
        compose.onNodeWithText("Load with mobile data (this once)").performClick()
        assertEquals(1, loads)
    }

    // ---- similar ----

    @Test
    fun `the similar row for a show lists the titles and opens one`() {
        val other = title("tt2", "Severance", genres = listOf("Drama"))
        val opened = mutableListOf<Title>()
        show(stateOf(similar = listOf(other)), TitleDetailActions(onOpenTitle = { opened += it }))
        assertTextExists("Similar shows")
        scrollBodyTo("Severance")
        compose.onAllNodesWithText("Severance").onFirst().performClick()
        assertEquals(listOf(other), opened)
    }

    @Test
    fun `the similar row for a movie says movies`() {
        val movie = title("tt5", "Film", kind = TitleKind.MOVIE)
        val other = title("tt6", "Other film", kind = TitleKind.MOVIE)
        show(stateOf(details = detailsOf(movie), similar = listOf(other)))
        assertTextExists("Similar movies")
    }

    @Test
    fun `no similar titles means no row and no heading`() {
        show(stateOf(similar = emptyList()))
        assertTextMissing("Similar")
    }

    @Test
    fun `a heart on a similar card toggles that title`() {
        val other = title("tt2", "Severance", genres = listOf("Drama"))
        val toggled = mutableListOf<Title>()
        show(stateOf(similar = listOf(other)), TitleDetailActions(onToggleLike = { toggled += it }))
        scrollBodyTo("Severance")
        compose.onAllNodesWithContentDescription("Like Severance").onFirst().performClick()
        assertEquals(listOf(other), toggled)
    }

    // ---- cast ----

    private val cast = listOf(
        CastMember("Rebecca Ferguson", "Juliette", "https://img/rf.jpg"),
        CastMember("Common Actor", null, null),
    )

    @Test
    fun `the cast row lists names and characters`() {
        show(stateOf(details = detailsOf(cast = cast)))
        assertTextExists("Cast")
        assertTextExists("Rebecca Ferguson")
        assertTextExists("Juliette")
        assertTextExists("Common Actor")
    }

    @Test
    fun `a person without a photo shows initials`() {
        show(stateOf(details = detailsOf(cast = cast)))
        assertTextExists("CA")
    }

    @Test
    fun `a person without a character shows no character line`() {
        show(stateOf(details = detailsOf(cast = listOf(CastMember("Common Actor", null, null)))))
        assertTextExists("Common Actor")
        assertEquals(0, compose.onAllNodesWithText("null", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun `the same actor playing two characters does not crash the cast row`() {
        val twoRoles = listOf(
            CastMember("Voice Actor", "Bart", null),
            CastMember("Voice Actor", "Lisa", null),
        )
        show(stateOf(details = detailsOf(cast = twoRoles)))
        scrollBodyTo("Cast")
        assertTextExists("Bart")
        assertTextExists("Lisa")
    }

    @Test
    fun `the same title twice in the similar row does not crash`() {
        val other = title("tt2", "Other Show", genres = listOf("Drama"))
        show(stateOf(similar = listOf(other, other)))
        scrollBodyTo("Similar shows")
        assertTextExists("Other Show")
    }

    @Test
    fun `no cast data means no cast row`() {
        show(stateOf(details = detailsOf(cast = emptyList())))
        compose.onAllNodesWithText("Cast").assertCountEquals(0)
    }

    @Test
    fun `cast members are tappable and open the Cast page (design cast-filmography)`() {
        show(stateOf(details = detailsOf(cast = cast)))
        compose.onNodeWithText("Rebecca Ferguson").assertExists()
        compose.onAllNodes(hasClickAction() and androidx.compose.ui.test.hasText("Rebecca Ferguson", substring = true))
            .assertCountEquals(1)
    }

    // ---- trailer ----

    private val trailer = "https://www.youtube.com/watch?v=abc123"

    @Test
    fun `a trailer link shows the button and opens the link outside the app`() {
        val opened = mutableListOf<String>()
        show(stateOf(details = detailsOf(trailerUrl = trailer)), TitleDetailActions(onOpenTrailer = { opened += it }))
        assertTextExists("Watch trailer")
        assertTextExists("Opens YouTube outside the app")

        compose.onNodeWithText("Watch trailer").assertIsEnabled().performClick()

        assertEquals(listOf(trailer), opened)
    }

    @Test
    fun `no trailer link means no trailer button`() {
        show(stateOf(details = detailsOf(trailerUrl = null)))
        assertTextMissing("Watch trailer")
    }

    @Test
    fun `off Wi-Fi the trailer button is visible but disabled with a note`() {
        val opened = mutableListOf<String>()
        show(stateOf(details = detailsOf(trailerUrl = trailer), onWifi = false), TitleDetailActions(onOpenTrailer = { opened += it }))

        compose.onNodeWithText("Watch trailer").assertExists().assertIsNotEnabled()
        assertTextExists("Connect to Wi-Fi to watch the trailer.")
        compose.onNodeWithText("Watch trailer").performClick()
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun `the trailer stays disabled off Wi-Fi even for a fresh load or a failed refresh with a saved copy`() {
        val details = detailsOf(trailerUrl = trailer)
        show(stateOf(details = details, load = DetailsState.Loaded(details), onWifi = false))
        compose.onNodeWithText("Watch trailer").assertIsNotEnabled()
    }

    @Test
    fun `a failed refresh with a saved copy off Wi-Fi keeps the trailer disabled`() {
        val details = detailsOf(trailerUrl = trailer)
        val saved = SavedTitleDetails(details, Instant.parse("2026-11-02T10:00:00Z"))
        show(stateOf(details = details, load = DetailsState.Failed(saved), onWifi = false))
        compose.onNodeWithText("Watch trailer").assertIsNotEnabled()
    }

    @Test
    fun `an offline saved copy on Wi-Fi again has the trailer enabled`() {
        val details = detailsOf(trailerUrl = trailer)
        show(stateOf(details = details, load = DetailsState.Loaded(details, offlineSavedAt = Instant.parse("2026-11-02T10:00:00Z")), onWifi = true))
        compose.onNodeWithText("Watch trailer").assertIsEnabled()
    }

    // ---- buttons before the title is known ----

    @Test
    fun `with no title known the like and watch later buttons are visible but disabled`() {
        show(stateOf(details = null, load = DetailsState.Loading(null), title = null))
        compose.onNodeWithText("Like").assertExists().assertIsNotEnabled()
        compose.onNodeWithText("Watch later").assertExists().assertIsNotEnabled()
    }

    @Test
    fun `once the title is known the buttons are enabled while the details still load`() {
        show(stateOf(details = null, load = DetailsState.Loading(null), title = silo))
        compose.onNodeWithText("Like").assertIsEnabled()
        compose.onNodeWithText("Watch later").assertIsEnabled()
    }

    @Test
    fun `the trailer is hidden while an error without a copy is shown`() {
        show(stateOf(details = null, load = DetailsState.Failed(null)))
        compose.onAllNodesWithText("Watch trailer").assertCountEquals(0)
        compose.onAllNodesWithText("Cast").assertCountEquals(0)
    }
}

/** Phone portrait. */
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class TitleDetailContentPortraitTest : TitleDetailContentTestBase()

/** Phone landscape (two panes). */
@Config(sdk = [34], qualifiers = "w891dp-h411dp-land")
class TitleDetailContentLandscapeTest : TitleDetailContentTestBase()

/** Tablet portrait. */
@Config(sdk = [34], qualifiers = "w800dp-h1280dp-port")
class TitleDetailContentTabletPortraitTest : TitleDetailContentTestBase()

/** Tablet landscape. */
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class TitleDetailContentTabletLandscapeTest : TitleDetailContentTestBase()

/**
 * Under about 320dp wide the Mark watched control shows only its check icon (design: mark-episode-watched), so it
 * still has to be reachable by its content description and keep working.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w300dp-h640dp-port")
class TitleDetailContentNarrowPhoneTest {
    @get:Rule
    val compose = createComposeRule()

    private val silo = title("tt1", "Silo", service = Service.APPLE_TV_PLUS, genres = listOf("Drama"), year = 2023)
    private val tiles = EpisodeTiles(
        lastAired = AiredEpisodeTile(EpisodeRef(3, 4), "Cold Open", LocalDate.of(2026, 11, 2), EpisodeFreshness.NEW),
        next = null,
    )

    private fun show(watched: Boolean, actions: TitleDetailActions = TitleDetailActions()) {
        val details = TitleDetails(silo, "Overview", 55)
        val state = TitleDetailUiState(
            ref = TitleRef("tt1", TitleKind.TV), title = silo, load = DetailsState.Loaded(details), details = details,
            episodeTiles = tiles, badge = DetailBadge.NEW_EPISODE, lastAiredWatched = watched,
        )
        compose.setContent { TvGuideTheme { TitleDetailContent(state, actions) } }
    }

    @Test
    fun `the control shows only an icon but is found by its description and toggles`() {
        var toggles = 0
        show(watched = false, TitleDetailActions(onToggleLastAiredWatched = { toggles++ }))

        compose.onAllNodesWithText("Mark watched").assertCountEquals(0) // no text label
        compose.onNodeWithTag(BODY_TAG).performScrollToNode(hasContentDescription("Mark watched")) // small screen: scroll to it
        compose.onNode(hasContentDescription("Mark watched") and hasClickAction()).performClick()
        assertEquals(1, toggles)
    }

    @Test
    fun `the watched icon control is described as Watched and the kicker still says so`() {
        show(watched = true)
        compose.onNode(hasContentDescription("Watched") and hasClickAction()).assertExists()
        compose.onAllNodesWithText("Last aired · NEW · Watched", substring = true).onFirst().assertExists()
    }
}

/**
 * The Mark watched / Watched label must never be cut off (owner screenshot showed "Mar" / "Wat" on a normal phone).
 * Robolectric draws text with tiny fake glyph widths that do not grow with the font, so the screen density is shrunk
 * instead: the old fixed 48dp control then becomes narrower than its label. A clipped label is laid out narrower than
 * the width its own text needs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-port")
class TitleDetailContentLabelNotClippedTest {
    private val TINY_DENSITY_FACTOR = 0.25f

    @get:Rule
    val compose = createComposeRule()

    private val silo = title("tt1", "Silo", service = Service.APPLE_TV_PLUS, genres = listOf("Drama"), year = 2023)
    private val tiles = EpisodeTiles(
        lastAired = AiredEpisodeTile(EpisodeRef(3, 4), "Cold Open", LocalDate.of(2026, 11, 2), EpisodeFreshness.NEW),
        next = null,
    )

    private fun show(watched: Boolean) {
        val details = TitleDetails(silo, "Overview", 55)
        val state = TitleDetailUiState(
            ref = TitleRef("tt1", TitleKind.TV), title = silo, load = DetailsState.Loaded(details), details = details,
            episodeTiles = tiles, badge = DetailBadge.NEW_EPISODE, lastAiredWatched = watched,
        )
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density * TINY_DENSITY_FACTOR)) {
                TvGuideTheme { TitleDetailContent(state, TitleDetailActions()) }
            }
        }
    }

    private fun assertLabelFullyShown(label: String) {
        compose.onNodeWithTag(BODY_TAG).performScrollToNode(hasText(label) and hasClickAction())
        val results = mutableListOf<TextLayoutResult>()
        compose.onNode(hasText(label) and hasClickAction()).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult]
            .action?.invoke(results)
        val layout = results.single()
        assertEquals(1, layout.lineCount)
        assertTrue(
            "label is clipped: width ${layout.size.width} < needed ${layout.multiParagraph.maxIntrinsicWidth}",
            layout.size.width >= Math.ceil(layout.multiParagraph.maxIntrinsicWidth.toDouble()).toInt(),
        )
    }

    @Test
    fun `the Mark watched label is shown completely`() {
        show(watched = false)
        assertLabelFullyShown("Mark watched")
    }

    @Test
    fun `the Watched label is shown completely`() {
        show(watched = true)
        assertLabelFullyShown("Watched")
    }
}
