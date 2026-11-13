package com.tvguide.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.tvguide.app.MainActivity
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind

/** Builds and reads the intent that opens the app straight on one title's detail screen (used by the home widget). */
object OpenTitleIntent {
    private const val EXTRA_TITLE_ID = "open_title_id"
    private const val EXTRA_TITLE_KIND = "open_title_kind"

    /**
     * An intent for [MainActivity] that opens the detail of [ref]. The data Uri only makes each title's intent
     * different, otherwise Android would reuse the pending intent of another row.
     */
    fun create(context: Context, ref: TitleRef): Intent = Intent(context, MainActivity::class.java)
        .setData(Uri.parse("tvguide://title/${ref.kind.name}/${ref.id}"))
        .putExtra(EXTRA_TITLE_ID, ref.id)
        .putExtra(EXTRA_TITLE_KIND, ref.kind.name)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    /** The title [intent] asks to open, or null for a normal launch or a damaged intent. */
    fun titleFrom(intent: Intent?): TitleRef? {
        val id = intent?.getStringExtra(EXTRA_TITLE_ID)?.takeIf { it.isNotBlank() } ?: return null
        val kind = TitleKind.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_TITLE_KIND) } ?: return null
        return TitleRef(id, kind)
    }
}
