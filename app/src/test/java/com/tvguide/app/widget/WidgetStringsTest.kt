package com.tvguide.app.widget

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tvguide.app.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The widget header texts: built from app_name (no hard-coded name) and capitalised "New and upcoming". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class WidgetStringsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `the header is the app name plus a capitalised suffix`() {
        assertEquals("Some App - New and upcoming", context.getString(R.string.widget_header, "Some App"))
    }

    @Test
    fun `the header follows the app name resource`() {
        val name = context.getString(R.string.app_name)
        assertEquals("$name - New and upcoming", context.getString(R.string.widget_header, name))
    }

    @Test
    fun `the picker preview suffix is capitalised and keeps its leading separator`() {
        assertEquals(" - New and upcoming", context.getString(R.string.widget_header_preview_suffix))
    }
}
