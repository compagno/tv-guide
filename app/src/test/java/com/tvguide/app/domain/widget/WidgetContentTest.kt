package com.tvguide.app.domain.widget

import org.junit.Assert.assertEquals
import org.junit.Test

/** Whether the widget list scrolls. */
class WidgetContentTest {
    private fun item(id: String) = WidgetItem(id, id, null, WidgetItemKind.NEW, "NEW")
    private fun content(count: Int) = WidgetContent((1..count).map { item("t$it") })

    @Test
    fun `an empty widget does not scroll`() = assertEquals(false, content(0).scrolls)

    @Test
    fun `one item does not scroll`() = assertEquals(false, content(1).scrolls)

    @Test
    fun `two items scroll`() = assertEquals(true, content(2).scrolls)

    @Test
    fun `ten items scroll`() = assertEquals(true, content(WidgetContent.MAX_ITEMS).scrolls)

    @Test
    fun `the cap stays 10`() = assertEquals(10, WidgetContent.MAX_ITEMS)
}
