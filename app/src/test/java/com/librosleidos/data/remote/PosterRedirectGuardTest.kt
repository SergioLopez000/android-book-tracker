package com.librosleidos.data.remote

import java.io.IOException
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** metadata-proxy slice 11 hardening: a poster request never follows a redirect off its host. */
class PosterRedirectGuardTest {

    private val requested = mutableListOf<String>()

    /** Terminal fake: [routes] maps a URL to its redirect target, else answers 200. */
    private fun client(routes: Map<String, String>): OkHttpClient {
        val fake = Interceptor { chain ->
            val url = chain.request().url.toString()
            requested += url
            val location = routes[url]
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (location == null) 200 else 302)
                .message(if (location == null) "OK" else "Found")
                .body(ByteArray(0).toResponseBody())
                .apply { if (location != null) header("Location", location) }
                .build()
        }
        return OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .addInterceptor(PosterRedirectGuard("image.tmdb.org"))
            .addInterceptor(fake).build()
    }

    private fun get(client: OkHttpClient, url: String): Response =
        client.newCall(Request.Builder().url(url).build()).execute()

    private fun assertBlocked(client: OkHttpClient, url: String) {
        try {
            get(client, url).close()
            fail("redirect must be blocked")
        } catch (_: IOException) {
            // expected
        }
    }

    @Test
    fun `poster redirect to another host is not followed`() {
        val start = "https://image.tmdb.org/t/p/w185/a.jpg"
        assertBlocked(client(mapOf(start to "https://evil.example/x.jpg")), start)
        assertEquals(listOf(start), requested)
    }

    @Test
    fun `poster redirect to http or a lookalike host is not followed`() {
        val start = "https://image.tmdb.org/t/p/w185/a.jpg"
        assertBlocked(client(mapOf(start to "http://image.tmdb.org/x.jpg")), start)
        assertBlocked(client(mapOf(start to "https://image.tmdb.org.evil.example/x")), start)
        assertEquals(listOf(start, start), requested)
    }

    @Test
    fun `poster redirect on the same host is followed`() {
        val start = "https://image.tmdb.org/t/p/w185/a.jpg"
        val end = "https://image.tmdb.org/t/p/w185/b.jpg"
        get(client(mapOf(start to "/t/p/w185/b.jpg")), start).use { assertEquals(200, it.code) }
        assertEquals(listOf(start, end), requested)
    }

    @Test
    fun `redirect loops on the poster host stop`() {
        val a = "https://image.tmdb.org/a"
        assertBlocked(client(mapOf(a to a)), a)
        assertTrue(requested.size <= 6)
    }

    @Test
    fun `other hosts such as book covers keep following redirects`() {
        val start = "https://books.google.com/c?id=1"
        val end = "https://books.googleusercontent.com/c.jpg"
        get(client(mapOf(start to end)), start).use { assertEquals(200, it.code) }
        assertEquals(listOf(start, end), requested)
    }

    @Test
    fun `poster redirect to another port on the same host is not followed`() {
        val start = "https://image.tmdb.org/t/p/w185/a.jpg"
        assertBlocked(client(mapOf(start to "https://image.tmdb.org:8443/t/p/w185/b.jpg")), start)
        assertEquals(listOf(start), requested)
    }

    @Test
    fun `poster redirect tricks are not followed`() {
        val start = "https://image.tmdb.org/t/p/w185/a.jpg"
        listOf(
            "https://image.tmdb.org./x.jpg",
            "https://image.tmdb.org@evil.example/x.jpg",
            "//evil.example/x.jpg",
            "ftp://image.tmdb.org/x.jpg"
        ).forEach { assertBlocked(client(mapOf(start to it)), start) }
    }
}
