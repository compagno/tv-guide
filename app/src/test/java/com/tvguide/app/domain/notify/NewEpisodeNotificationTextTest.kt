package com.tvguide.app.domain.notify

import com.tvguide.app.domain.model.EpisodeRef
import com.tvguide.app.testutil.title
import org.junit.Assert.assertEquals
import org.junit.Test

/** The text of the single grouped notification. */
class NewEpisodeNotificationTextTest {
    private fun alert(name: String, season: Int, number: Int) =
        NewEpisodeAlert(title(name.lowercase(), name), EpisodeRef(season, number))

    @Test
    fun `one episode keeps the familiar wording`() {
        val text = NewEpisodeNotificationText.of(listOf(alert("Silo", 3, 4)))
        assertEquals(NotificationText("New episode: Silo", "S3 E4 is out now"), text)
    }

    @Test
    fun `several episodes give a count and name every show with its episode`() {
        val text = NewEpisodeNotificationText.of(listOf(alert("Silo", 3, 4), alert("Andor", 2, 1), alert("Slow Horses", 5, 6)))
        assertEquals(NotificationText("3 new episodes", "Silo S3 E4, Andor S2 E1, Slow Horses S5 E6"), text)
    }

    @Test
    fun `two episodes of the same show are both listed`() {
        val text = NewEpisodeNotificationText.of(listOf(alert("Silo", 3, 4), alert("Silo", 3, 5)))
        assertEquals(NotificationText("2 new episodes", "Silo S3 E4, Silo S3 E5"), text)
    }

    @Test
    fun `an empty list is never shown but still gives a defined text`() {
        assertEquals(NotificationText("No new episodes", ""), NewEpisodeNotificationText.of(emptyList()))
    }
}
