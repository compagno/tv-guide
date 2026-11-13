package com.tvguide.app.domain.widget

import com.tvguide.app.domain.detail.TitleDetailsStore
import com.tvguide.app.domain.episodes.WatchedEpisodes
import com.tvguide.app.domain.taste.TasteRepository
import java.time.Clock

/** Works out what the home widget shows from saved data only (Room and DataStore, never the network). */
class WidgetItemsProvider(
    private val taste: TasteRepository,
    private val details: TitleDetailsStore,
    private val watched: WatchedEpisodes,
    private val clock: Clock,
) {
    /** Liked shows with a NEW or UPCOMING episode, ordered and capped. */
    suspend fun load(): WidgetContent = WidgetContent(emptyList(), 0) // stub: red-first
}
