package com.tvguide.app.data.remote

import com.tvguide.app.data.remote.tvmaze.TvMazeParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Episode names feed the "Last aired" / "Coming soon" tiles. */
class TvMazeEpisodeNameTest {
    @Test
    fun `episode names are read`() {
        val json = "[{\"season\":1,\"number\":2,\"airdate\":\"2026-11-02\",\"name\":\"Cold Open\"}]"
        assertEquals("Cold Open", TvMazeParser.parseEpisodes(json).single().name)
    }

    @Test
    fun `a missing or blank name is null`() {
        val json = "[{\"season\":1,\"number\":1,\"airdate\":\"2026-11-02\"},{\"season\":1,\"number\":2,\"airdate\":\"2026-11-09\",\"name\":\"  \"}]"
        val episodes = TvMazeParser.parseEpisodes(json)
        assertEquals(2, episodes.size)
        assertNull(episodes[0].name)
        assertNull(episodes[1].name)
    }
}
