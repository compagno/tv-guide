package com.tvguide.app.ui.detail

import android.content.Intent

/**
 * Opens a trailer link in YouTube (or the browser) outside the app. [startActivity] starts the intent;
 * it is passed in so the logic can be tested. STUB: written test-first.
 */
class TrailerLauncher(private val startActivity: (Intent) -> Unit) {
    /** Opens [url] exactly as given. Returns false (no crash) when no app can open it. */
    fun open(url: String): Boolean = TODO("Trailer feature")
}
