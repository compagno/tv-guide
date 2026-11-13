package com.tvguide.app.testutil

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight

/**
 * The real text layouts of every node in the collection (a text can appear in more than one place on a screen).
 *
 * A poster without a picture draws its title name again inside the poster art (small, extra bold, boxed in, so it
 * is always "cut"). That placeholder is not the text under test, so it is left out here.
 */
fun SemanticsNodeInteractionCollection.textLayouts(): List<TextLayoutResult> =
    fetchSemanticsNodes().mapNotNull { node ->
        val results = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        results.firstOrNull()
    }.filterNot { it.isPosterPlaceholder() }

private const val PLACEHOLDER_MAX_FONT_SIZE = 16f

private fun TextLayoutResult.isPosterPlaceholder(): Boolean {
    val style = layoutInput.style
    return style.fontWeight == FontWeight.ExtraBold && style.fontSize.value <= PLACEHOLDER_MAX_FONT_SIZE
}
