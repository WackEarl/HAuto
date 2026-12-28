package com.wackearl.hauto.network

import com.wackearl.hauto.R
import com.wackearl.hauto.text.XmlTextSource
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.ServerSocket
import java.util.concurrent.TimeUnit

class HomeAssistantClientTest {

    private val texts = XmlTextSource()
    private lateinit var server: MockWebServer
    private lateinit var client: HomeAssistantClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(1, TimeUnit.SECONDS)
            .readTimeout(1, TimeUnit.SECONDS)
            .writeTimeout(1, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
        client = HomeAssistantClient(texts, httpClient = okHttp)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun callServiceSendsPostWithBearerTokenAndEntityPayload() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))

        val result = client.callService(
            primaryUrl = server.url("/").toString(),
            fallbackUrl = null,
            token = "test-secret-token",
            domain = "light",
            service = "turn_on",
            entityId = "light.example",
        )

        assertTrue(result is HaResult.Success)
        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/api/services/light/turn_on", recorded.path)
        assertEquals("Bearer test-secret-token", recorded.getHeader("Authorization"))
        assertEquals("""{"entity_id":"light.example"}""", recorded.body.readUtf8())
    }

    @Test
    fun mapsHttpStatusCodesToExpectedErrors() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))
        val r401 = client.testConnection(server.url("/").toString(), null, "tok")
        assertEquals(texts.get(R.string.error_invalid_token), (r401 as HaResult.Error).message)

        server.enqueue(MockResponse().setResponseCode(404))
        val r404 = client.testConnection(server.url("/").toString(), null, "tok")
        assertEquals("HTTP error 404", (r404 as HaResult.Error).message)

        server.enqueue(MockResponse().setResponseCode(500))
        val r500 = client.testConnection(server.url("/").toString(), null, "tok")
        assertEquals("HTTP error 500", (r500 as HaResult.Error).message)
    }

    @Test
    fun timeoutAfterSendingReturnsUnclearAndDoesNotCallFallback() = runTest {
        val fallbackServer = MockWebServer()
        fallbackServer.start()
        try {
            server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
            fallbackServer.enqueue(MockResponse().setResponseCode(200).setBody("[]"))

            val result = client.callService(
                primaryUrl = server.url("/").toString(),
                fallbackUrl = fallbackServer.url("/").toString(),
                token = "tok",
                domain = "light",
                service = "turn_on",
                entityId = "light.example",
            )

            assertTrue(result is HaResult.Error)
            assertEquals(texts.get(R.string.error_unclear_state), (result as HaResult.Error).message)
            assertEquals("Fallback must not be called after request was sent", 0, fallbackServer.requestCount)
        } finally {
            fallbackServer.shutdown()
        }
    }

    @Test
    fun connectFailureBeforeSendingUsesFallbackUrl() = runTest {
        val unusedPort = ServerSocket(0).use { it.localPort }
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"message":"API running."}"""))

        val result = client.testConnection(
            primaryUrl = "http://127.0.0.1:$unusedPort",
            fallbackUrl = server.url("/").toString(),
            token = "tok",
        )

        assertTrue(result is HaResult.Success)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun connectFailureWithoutFallbackReturnsNoConnectionError() = runTest {
        val unusedPort = ServerSocket(0).use { it.localPort }

        val result = client.testConnection(
            primaryUrl = "http://127.0.0.1:$unusedPort",
            fallbackUrl = null,
            token = "tok",
        )

        assertTrue(result is HaResult.Error)
        assertEquals(texts.get(R.string.error_no_connection), (result as HaResult.Error).message)
    }
}
