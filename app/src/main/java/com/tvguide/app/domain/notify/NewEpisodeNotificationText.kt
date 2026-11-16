package com.tvguide.app.domain.notify

import com.tvguide.app.domain.episodes.EpisodeInfoFormatter

/** What the notification says. */
data class NotificationText(val title: String, val body: String)

/** Builds the text of the ONE grouped notification for the new episodes that were held until the alert time. */
object NewEpisodeNotificationText {
    /** One episode: "New episode: Silo" / "S3 E4 is out now". Several: "3 new episodes" / "Silo S3 E4, Andor S2 E1, ...". */
    fun of(alerts: List<NewEpisodeAlert>): NotificationText = when (alerts.size) {
        0 -> NotificationText("No new episodes", "") // never shown: delivery skips an empty list
        1 -> alerts.single().let {
            NotificationText("New episode: ${it.title.name}", EpisodeInfoFormatter.badge(it.episode) + " is out now")
        }
        else -> NotificationText(
            "${alerts.size} new episodes",
            alerts.joinToString(", ") { "${it.title.name} ${EpisodeInfoFormatter.badge(it.episode)}" },
        )
    }
}
