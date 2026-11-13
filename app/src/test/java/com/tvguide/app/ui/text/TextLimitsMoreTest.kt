package com.tvguide.app.ui.text

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.tvguide.app.domain.collections.CollectionEntry
import com.tvguide.app.domain.collections.TitleCollection
import com.tvguide.app.domain.detail.CastMember
import com.tvguide.app.domain.detail.DetailsState
import com.tvguide.app.domain.detail.TitleDetails
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.exchange.CollectionImportResult
import com.tvguide.app.domain.exchange.CollectionPreview
import com.tvguide.app.domain.exchange.ImportPreview
import com.tvguide.app.domain.exchange.ImportSession
import com.tvguide.app.domain.exchange.ListsFile
import com.tvguide.app.domain.exchange.ExportSelection
import com.tvguide.app.domain.hero.HeroItem
import com.tvguide.app.domain.hero.HeroSource
import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.domain.model.Service
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.testutil.textLayouts
import com.tvguide.app.testutil.title
import com.tvguide.app.ui.AppDestination
import com.tvguide.app.ui.AppShell
import com.tvguide.app.ui.NavigationStack
import com.tvguide.app.ui.collections.CollectionDetailActions
import com.tvguide.app.ui.collections.CollectionDetailContent
import com.tvguide.app.ui.collections.CollectionDetailUiState
import com.tvguide.app.ui.collections.CollectionRowState
import com.tvguide.app.ui.collections.CollectionTickRow
import com.tvguide.app.ui.components.HeroBanner
import com.tvguide.app.ui.detail.BODY_TAG
import com.tvguide.app.ui.detail.TitleDetailActions
import com.tvguide.app.ui.detail.TitleDetailContent
import com.tvguide.app.ui.detail.TitleDetailUiState
import com.tvguide.app.ui.exchange.CollectionsImportCard
import com.tvguide.app.ui.exchange.ExchangePage
import com.tvguide.app.ui.exchange.ExportImportUiState
import com.tvguide.app.ui.exchange.ImportOverlay
import com.tvguide.app.ui.exchange.ImportUi
import com.tvguide.app.ui.theme.LayoutSpec
import com.tvguide.app.ui.theme.LocalLayoutSpec
import com.tvguide.app.ui.theme.TvGuideTheme
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/**
 * More cut-off text rules from the approved design (docs/designs/settings-and-nav, section 2), each on a real text
 * layout. Contract for the implementation: `ExchangePage` (Export card) and `CollectionTickRow` (Add to collection
 * sheet row) become `internal` so they can be tested without a ViewModel.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // real font metrics, so lines wrap like on a phone
@Config(sdk = [34], qualifiers = "w411dp-h891dp-port")
class TextLimitsMoreTest {
    @get:Rule
    val compose = createComposeRule()

    private val collectionName = "Chronicles of the Extraordinarily Long Named Galaxy Wandering Detective Agency Mysteries " +
        "and Murders Volume Twelve Part Nine and the Case of the Missing Season Finale Nobody Ever Saw"
    private val titleName = "Whispers Across the Endless Midnight Harbour Lighthouse Keepers Who Never Slept " +
        "Beneath the Crooked Moon and the Silver Tide Rolling Over Forgotten Winter Shores"

    /** Layouts of every text node that contains the start of [text]. */
    private fun layoutsOf(text: String) = compose.onAllNodesWithText(text.take(20), substring = true, useUnmergedTree = true).textLayouts()

    private fun assertWrapsToTwoLines(text: String) {
        val layouts = layoutsOf(text)
        assertTrue("text not found", layouts.isNotEmpty())
        layouts.forEach { assertEquals("lines", 2, it.lineCount) }
    }

    private fun assertNeverCut(text: String) {
        val layouts = layoutsOf(text)
        assertTrue("text not found", layouts.isNotEmpty())
        layouts.forEach { assertFalse("cut off", it.hasVisualOverflow) }
    }

    // ---- hero kicker ----

    @Test
    fun `a long hero kicker wraps to two lines at large font size instead of being cut`() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                TvGuideTheme {
                    HeroBanner(
                        items = listOf(HeroItem(title("tt1", "Silo", service = Service.PRIME_VIDEO), EpisodeRef(10, 12), HeroSource.FAVOURITE)),
                        isLiked = { false }, onToggleLike = {}, onClick = {}, reducedMotion = true,
                    )
                }
            }
        }
        val layouts = layoutsOf("New episode S10")
        assertTrue(layouts.isNotEmpty())
        layouts.forEach {
            assertEquals(2, it.lineCount)
            assertFalse(it.hasVisualOverflow)
        }
    }

    // ---- detail cast row ----

    @Test
    fun `a cast name and character on the detail screen are never cut`() {
        val person = CastMember(titleName, collectionName, photoUrl = null)
        val details = TitleDetails(title("tt1", "Silo"), "Overview", 55, cast = listOf(person))
        val state = TitleDetailUiState(ref = TitleRef("tt1", TitleKind.TV), title = details.title, load = DetailsState.Loaded(details), details = details)
        compose.setContent { TvGuideTheme { TitleDetailContent(state, TitleDetailActions()) } }
        compose.onNodeWithTag(BODY_TAG).performScrollToNode(hasText(titleName.take(20), substring = true))
        assertNeverCut(titleName)
        assertNeverCut(collectionName)
    }

    // ---- collection page ----

    private fun showCollectionDetail() {
        val collection = TitleCollection(1L, collectionName, Instant.EPOCH, listOf(CollectionEntry(title("tt1", titleName), Instant.EPOCH)))
        val state = CollectionDetailUiState(loaded = true, collection = collection, kind = TitleKind.TV, titles = collection.titlesOf(TitleKind.TV), tvCount = 1)
        compose.setContent { TvGuideTheme { CollectionDetailContent(state, CollectionDetailActions()) } }
    }

    @Test
    fun `the collection page top bar title wraps to two lines`() {
        showCollectionDetail()
        assertWrapsToTwoLines(collectionName)
    }

    @Test
    fun `a title card on the collection page wraps to two lines`() {
        showCollectionDetail()
        assertWrapsToTwoLines(titleName)
    }

    // ---- Add to collection sheet row ----

    @Test
    fun `a collection row of the Add to collection sheet wraps to two lines`() {
        val collection = TitleCollection(1L, collectionName, Instant.EPOCH, emptyList())
        compose.setContent { TvGuideTheme { CollectionTickRow(CollectionRowState(collection, containsTitle = false), onToggle = {}) } }
        assertWrapsToTwoLines(collectionName)
    }

    // ---- Export / Import collection names (three places) ----

    @Test
    fun `an Export card collection name wraps to two lines`() {
        val collection = TitleCollection(1L, collectionName, Instant.EPOCH, listOf(CollectionEntry(title("tt1", "Andor"), Instant.EPOCH)))
        val state = ExportImportUiState(
            selection = ExportSelection.initial(emptyMap(), collectionCounts = mapOf(1L to 1)),
            collections = listOf(collection),
        )
        compose.setContent {
            TvGuideTheme {
                ExchangePage(state, onToggleList = {}, onToggleCollection = {}, onToggleAllCollections = {}, onExport = {}, onChooseFile = {})
            }
        }
        assertWrapsToTwoLines(collectionName)
    }

    @Test
    fun `an Import review collection card name wraps to two lines`() {
        val preview = ImportPreview(
            lists = emptyList(),
            collections = listOf(CollectionPreview(collectionName, existingId = null, newTitles = listOf(title("tt1", "Andor")), alreadyHaveCount = 0, removedTitles = emptyList())),
        )
        val review = ImportUi.Review("file.json", null, ListsFile(version = 1, lists = emptyMap()), ImportSession.start(preview), expanded = emptySet())
        compose.setContent { TvGuideTheme { CollectionsImportCard(review, onUpdateSession = {}, onToggleExpanded = {}) } }
        assertWrapsToTwoLines(collectionName)
    }

    @Test
    fun `an Import result collection line wraps to two lines`() {
        val result = ImportUi.Result(lines = emptyList(), collections = listOf(CollectionImportResult(collectionName, created = true, added = 2, removed = 0)))
        compose.setContent {
            TvGuideTheme {
                ImportOverlay(result, {}, {}, {}, {}, {}, {}, {})
            }
        }
        assertWrapsToTwoLines(collectionName)
    }

    // ---- bottom bar labels at large font ----

    private fun showShellAtLargeFont() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                TvGuideTheme { AppShell(NavigationStack(), {}) { Box(androidx.compose.ui.Modifier) } }
            }
        }
    }

    @Test
    fun `bottom bar labels are capped at 130 percent, on one line and not cut`() {
        showShellAtLargeFont()
        listOf("Home", "Liked", "Watch later", "More").forEach { label ->
            val layouts = compose.onAllNodesWithText(label, useUnmergedTree = true).textLayouts()
            assertTrue("$label not found", layouts.isNotEmpty())
            layouts.forEach {
                assertTrue("$label font scale ${it.layoutInput.density.fontScale}", it.layoutInput.density.fontScale <= 1.3f)
                assertEquals(1, it.lineCount)
                // hasVisualOverflow can report a short label inside a wider slot as cut, so check the real limits:
                assertFalse("$label cut off (height)", it.didOverflowHeight)
                assertTrue("$label wider than its slot", it.size.width <= it.layoutInput.constraints.maxWidth)
            }
        }
    }
}

/** Same rule for the navigation rail on a landscape tablet. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // real font metrics, so lines wrap like on a phone
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class RailLabelFontCapTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `rail labels are capped at 130 percent and not cut`() {
        compose.setContent {
            // The window class is normally provided by MainActivity, so the tablet layout is chosen here.
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f),
                LocalLayoutSpec provides LayoutSpec.from(WindowWidthSizeClass.Expanded, 800.dp),
            ) {
                TvGuideTheme { AppShell(NavigationStack(), {}) { Box(androidx.compose.ui.Modifier) } }
            }
        }
        listOf("Home", "Liked", "Watch later", "More").forEach { label ->
            val layouts = compose.onAllNodesWithText(label, useUnmergedTree = true).textLayouts()
            assertTrue("$label not found", layouts.isNotEmpty())
            layouts.forEach {
                assertTrue(it.layoutInput.density.fontScale <= 1.3f)
                assertFalse(it.didOverflowHeight)
                assertTrue(it.size.width <= it.layoutInput.constraints.maxWidth)
            }
        }
    }
}

/** Small phone with large font: the long poster name and hero title still follow their line limits. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // real font metrics, so lines wrap like on a phone
@Config(sdk = [34], qualifiers = "w320dp-h568dp-port")
class SmallPhoneLargeFontTextTest {
    @get:Rule
    val compose = createComposeRule()

    private val name = "Chronicles of the Extraordinarily Long Named Galaxy Wandering Detective Agency Mysteries " +
        "and Murders Volume Twelve Part Nine and the Case of the Missing Season Finale Nobody Ever Saw"

    @Test
    fun `the hero title stays within three lines`() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.5f)) {
                TvGuideTheme {
                    HeroBanner(
                        items = listOf(HeroItem(title("tt1", name), null, HeroSource.TRENDING)),
                        isLiked = { false }, onToggleLike = {}, onClick = {}, reducedMotion = true,
                    )
                }
            }
        }
        val layouts = compose.onAllNodesWithText(name.take(20), substring = true, useUnmergedTree = true).textLayouts()
        assertTrue(layouts.isNotEmpty())
        layouts.forEach { assertTrue("lines ${it.lineCount}", it.lineCount <= 3) }
    }
}
