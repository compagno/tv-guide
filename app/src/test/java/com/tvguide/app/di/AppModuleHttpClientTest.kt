package com.tvguide.app.di

import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The client Hilt hands to every API is built by a plain function, so it can be tested without Hilt.
 * This guards the wiring: a correct interceptor class that is never installed would pass every other test.
 */
class AppModuleHttpClientTest {
    private lateinit var server: MockWebServer

    @Before
    fun start() {
        server = MockWebServer().also { it.start() }
    }

    @After
    fun stop() = server.shutdown()

    @Test
    fun `production client sends a browser-like User-Agent and retries a 429 once`() {
        server.enqueue(MockResponse().setResponseCode(429))
        server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))

        AppModule.httpClient().newCall(Request.Builder().url(server.url("/x")).build()).execute().use { response ->
            assertEquals(200, response.code)
        }

        val first = server.takeRequest()
        val second = server.takeRequest()
        for (request in listOf(first, second)) {
            val agent = request.getHeader("User-Agent").orEmpty()
            assertTrue("User-Agent was '$agent'", agent.startsWith("Mozilla/"))
            assertFalse(agent.contains("okhttp", ignoreCase = true))
        }
    }

    @Test
    fun `Wikidata gets its own descriptive User-Agent`() {
        assertEquals("TVGuide/1.0 (personal app)", AppModule.userAgentsByHost["query.wikidata.org"])
    }
}
