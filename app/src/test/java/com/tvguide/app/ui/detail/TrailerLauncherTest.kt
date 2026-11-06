package com.tvguide.app.ui.detail

import android.content.ActivityNotFoundException
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The trailer opens outside the app as a plain "view this link" request. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrailerLauncherTest {
    private val url = "https://www.youtube.com/watch?v=abc123"

    @Test
    fun `opens the link exactly as given with a view request`() {
        val started = mutableListOf<Intent>()

        val opened = TrailerLauncher { started += it }.open(url)

        assertTrue(opened)
        assertEquals(1, started.size)
        assertEquals(Intent.ACTION_VIEW, started.single().action)
        assertEquals(url, started.single().data.toString())
    }

    @Test
    fun `a phone with nothing that can open the link does not crash`() {
        val opened = TrailerLauncher { throw ActivityNotFoundException("no app") }.open(url)
        assertFalse(opened)
    }

    @Test
    fun `other errors are not hidden`() {
        val result = runCatching { TrailerLauncher { throw IllegalStateException("bug") }.open(url) }
        assertTrue(result.exceptionOrNull() is IllegalStateException)
    }
}
