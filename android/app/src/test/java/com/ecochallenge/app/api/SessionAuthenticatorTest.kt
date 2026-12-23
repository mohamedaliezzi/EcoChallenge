package com.ecochallenge.app.api

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class SessionAuthenticatorTest {
    private class MemoryStore(@Volatile var access: String?, @Volatile var refresh: String?) : SessionStore {
        override fun token() = access
        override fun refreshToken() = refresh
        override fun userId() = 7L
        override fun save(token: String, refreshToken: String?, userId: Long) { access = token; refresh = refreshToken }
        override fun clear() { access = null; refresh = null }
    }

    private val server = MockWebServer()
    private val store = MemoryStore("old", "refresh-1")
    private val refreshes = AtomicInteger()
    private val expirations = AtomicInteger()
    private var refreshStatus = 200
    private var acceptedToken = "new"

    @Before fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when {
                request.path == "/api/auth/refresh" -> {
                    refreshes.incrementAndGet()
                    if (refreshStatus == 200) MockResponse().setBody("""{"token":"new","refreshToken":"refresh-2"}""")
                    else MockResponse().setResponseCode(refreshStatus)
                }
                request.path == "/api/auth/login" -> MockResponse().setResponseCode(401)
                request.getHeader("Authorization") == "Bearer $acceptedToken" -> MockResponse().setBody("ok")
                else -> MockResponse().setResponseCode(401)
            }
        }
        server.start()
    }

    @After fun stop() = server.shutdown()

    private fun client(): OkHttpClient {
        val base = OkHttpClient()
        return base.newBuilder()
            .addInterceptor { chain ->
                val token = store.token()
                chain.proceed(if (token == null) chain.request() else chain.request().newBuilder().header("Authorization", "Bearer $token").build())
            }
            .authenticator(SessionAuthenticator(store, server.url("/"), base) { expirations.incrementAndGet() })
            .build()
    }

    private fun get(client: OkHttpClient, path: String = "/api/users/me") =
        client.newCall(Request.Builder().url(server.url(path)).build()).execute().use { it.code }

    @Test fun expiredTokenIsRenewedAndRequestReplayed() {
        assertEquals(200, get(client()))
        assertEquals("new", store.access)
        assertEquals("refresh-2", store.refresh)
        assertEquals(0, expirations.get())
    }

    @Test fun parallelFailuresRenewOnlyOnce() {
        val client = client()
        val pool = Executors.newFixedThreadPool(8)
        val codes = pool.invokeAll(List(8) { Callable { get(client) } }).map { it.get() }
        pool.shutdown()
        assertEquals(List(8) { 200 }, codes)
        assertEquals(1, refreshes.get())
    }

    @Test fun rejectedRefreshEndsTheSession() {
        refreshStatus = 401
        assertEquals(401, get(client()))
        assertNull(store.access)
        assertEquals(1, expirations.get())
    }

    @Test fun serverFailureDuringRefreshKeepsTheSession() {
        refreshStatus = 503
        val error = runCatching { get(client()) }.exceptionOrNull()
        assertEquals(true, error is IOException)
        assertEquals("old", store.access)
        assertEquals(0, expirations.get())
    }

    @Test fun renewedTokenStillRefusedEndsTheSessionWithoutLooping() {
        acceptedToken = "never"
        assertEquals(401, get(client()))
        assertEquals(1, refreshes.get())
        assertEquals(1, expirations.get())
    }

    @Test fun wrongPasswordNeverTriggersRefresh() {
        assertEquals(401, get(client(), "/api/auth/login"))
        assertEquals(0, refreshes.get())
        assertEquals(0, expirations.get())
    }
}
