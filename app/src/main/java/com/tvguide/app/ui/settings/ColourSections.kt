package com.tvguide.app.ui.settings

import androidx.compose.runtime.saveable.Saver
import com.tvguide.app.domain.appearance.ColourGroup
import com.tvguide.app.domain.appearance.ColourKind

/** The tappable elements of the live strip at the top of the Colours page. */
enum class StripElement { LIKE, NEW, STAR, ERROR, WARNING, INFO, SUCCESS }

/** Which colour a strip element stands for: tapping the element works like tapping that colour's section. */
object ColourStrip {
    fun kindFor(element: StripElement): ColourKind = when (element) {
        StripElement.LIKE -> ColourKind.LIKE
        StripElement.NEW -> ColourKind.NEW
        StripElement.STAR -> ColourKind.STAR
        StripElement.ERROR -> ColourKind.ERROR
        StripElement.WARNING -> ColourKind.WARNING
        StripElement.INFO -> ColourKind.INFO
        StripElement.SUCCESS -> ColourKind.SUCCESS
    }
}

/**
 * Which accordion row of the Colours page is open and whether "More status colours" is expanded. Only one row is open at
 * a time. Pure state, so the rules are unit-tested.
 */
data class AccordionState(val open: ColourKind? = ColourKind.LIKE, val moreExpanded: Boolean = false) {
    /** A tap on the row header: opens it (closing the others), or closes it when it was open. */
    fun toggle(kind: ColourKind): AccordionState =
        // A row that is opened must be visible, so Info and Success also expand "More status colours".
        if (open == kind) copy(open = null) else reveal(kind)

    /** The strip was tapped: that row is open and visible (expanding "More status colours" for Info and Success), never closed. */
    fun reveal(kind: ColourKind): AccordionState = copy(open = kind, moreExpanded = moreExpanded || kind.group == ColourGroup.MORE)

    /** A tap on "More status colours". Collapsing it closes an open Info or Success row. */
    fun toggleMore(): AccordionState {
        val collapsing = moreExpanded
        val closesOpenRow = collapsing && open?.group == ColourGroup.MORE
        return copy(moreExpanded = !moreExpanded, open = if (closesOpenRow) null else open)
    }

    /** True when the row of [kind] is on screen. */
    fun isVisible(kind: ColourKind): Boolean = kind.group != ColourGroup.MORE || moreExpanded

    companion object {
        /** Keeps the state over a rotation. */
        val Saver: Saver<AccordionState, Any> = Saver(
            save = { listOf(it.open?.name ?: NONE, it.moreExpanded) },
            restore = { saved ->
                val list = saved as List<*>
                AccordionState(open = ColourKind.entries.firstOrNull { it.name == list[0] }, moreExpanded = list[1] as Boolean)
            },
        )

        private const val NONE = "NONE"
    }
}
