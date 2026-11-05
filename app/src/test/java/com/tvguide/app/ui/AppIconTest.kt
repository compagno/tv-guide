package com.tvguide.app.ui

import android.content.Context
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.core.app.ApplicationProvider
import com.tvguide.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The launcher icon is an adaptive icon with all three layers, the manifest uses it, and the app is named "TV Guide". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppIconTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `manifest points at the launcher icon`() {
        val info = context.applicationInfo
        assertEquals(R.mipmap.ic_launcher, info.icon)
    }

    @Test
    fun `launcher icons are adaptive with background foreground and monochrome layers`() {
        for (id in listOf(R.mipmap.ic_launcher, R.mipmap.ic_launcher_round)) {
            val icon = context.getDrawable(id)
            assertTrue("resource $id", icon is AdaptiveIconDrawable)
            icon as AdaptiveIconDrawable
            assertNotNull(icon.background)
            assertNotNull(icon.foreground)
            assertNotNull("themed icon layer", icon.monochrome)
        }
    }

    @Test
    fun `app is called TV Guide`() {
        assertEquals("TV Guide", context.getString(R.string.app_name))
    }
}
