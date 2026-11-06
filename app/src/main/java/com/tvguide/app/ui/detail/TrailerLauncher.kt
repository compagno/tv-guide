package com.tvguide.app.ui.detail

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri

/**
 * Opens a trailer link in YouTube (or the browser) outside the app. [startActivity] starts the intent;
 * it is passed in so the logic can be tested.
 */
class TrailerLauncher(private val startActivity: (Intent) -> Unit) {
    /** Opens [url] exactly as given. Returns false (no crash) when no app can open it. */
    fun open(url: String): Boolean = try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        true
    } catch (noApp: ActivityNotFoundException) {
        false
    }

    /** Like [open], and calls [onNoApp] (e.g. to show a message) when nothing could open the link. */
    fun openOrReport(url: String, onNoApp: () -> Unit) {
        if (!open(url)) onNoApp()
    }
}
