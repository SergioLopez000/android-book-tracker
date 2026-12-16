package com.librosleidos.data.remote

import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.MovieMetadata
import com.librosleidos.ui.auth.FakeAuthGateway
import java.io.IOException
import java.time.Year
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CallableMovieMetadataSourceTest {

    private class FakeCallable(private val responder: suspend (String) -> Any?) :
        MetadataCallable {
        val queries = mutableListOf<String>()

        override suspend fun call(query: String): Any? {
            queries += query
            return responder(query)
        }
    }

    private val poster = "https://image.tmdb.org/t/p/w185/a.jpg"

    private fun signedIn() = FakeAuthGateway(initialState = AuthState.SignedIn("uid-1"))

    private fun items(vararg item: Map<String, Any?>) = mapOf("items" to item.toList())

    private suspend fun parse(vararg item: Map<String, Any?>): List<MovieMetadata> =
        CallableMovieMetadataSource(FakeCallable { items(*item) }, signedIn())
            .search("dune").getOrThrow()

    @Test
    fun `signed-in maps items and ignores a director key`() = runTest {
        val callable = FakeCallable {
            items(
                mapOf("title" to "Dune", "year" to 2021, "posterUrl" to poster, "director" to "X")
            )
        }
        val result = CallableMovieMetadataSource(callable, signedIn()).search(" dune ")

        assertEquals(listOf(MovieMetadata("Dune", 2021, poster)), result.getOrThrow())
        assertEquals(listOf("dune"), callable.queries)
    }

    @Test
    fun `signed-out fails with zero calls`() = runTest {
        val callable = FakeCallable { error("must not be called") }
        val source = CallableMovieMetadataSource(
            callable,
            FakeAuthGateway(initialState = AuthState.SignedOut)
        )

        assertTrue(source.search("dune").isFailure)
        assertTrue(callable.queries.isEmpty())
    }

    @Test
    fun `poster on another port is dropped like the shared allowlist`() = runTest {
        val result = parse(
            mapOf("title" to "A", "posterUrl" to "https://image.tmdb.org:8443/t/p/w185/a.jpg"),
            mapOf("title" to "B", "posterUrl" to "https://image.tmdb.org:443/t/p/w185/b.jpg")
        )

        assertEquals(
            listOf(null, "https://image.tmdb.org:443/t/p/w185/b.jpg"),
            result.map {
                it.posterUrl
            }
        )
    }

    @Test
    fun `missing year and poster become null`() = runTest {
        assertEquals(listOf(MovieMetadata("Dune", null, null)), parse(mapOf("title" to "Dune")))
    }

    @Test
    fun `posters off the allowlisted https host are dropped`() = runTest {
        val bad = listOf(
            "http://image.tmdb.org/x",
            "https://evil.example/x",
            "https://image.tmdb.org.evil.example/x",
            "https://image.tmdb.org@evil.example/x",
            "https://user@image.tmdb.org/x",
            "https://image.tmdb.org/" + "a".repeat(300)
        )
        for (url in bad) {
            assertEquals(null, parse(mapOf("title" to "D", "posterUrl" to url)).single().posterUrl)
        }
    }

    @Test
    fun `year outside bounds or not an integer becomes null`() = runTest {
        val next = Year.now().value + 1
        for (year in listOf<Any>(1887, next, "2020", 2020.5, -1)) {
            assertEquals(null, parse(mapOf("title" to "D", "year" to year)).single().year)
        }
        assertEquals(1888, parse(mapOf("title" to "D", "year" to 1888)).single().year)
        val now = Year.now().value
        assertEquals(now, parse(mapOf("title" to "D", "year" to now)).single().year)
    }

    @Test
    fun `items without a title are skipped and long titles truncated`() = runTest {
        val result = parse(
            mapOf("year" to 2000),
            mapOf("title" to "  "),
            mapOf("title" to "t".repeat(400))
        )
        assertEquals(listOf("t".repeat(300)), result.map { it.title })
    }

    @Test
    fun `wrong shapes fail`() = runTest {
        for (payload in listOf<Any?>("x", null, mapOf("items" to "x"))) {
            val result = CallableMovieMetadataSource(FakeCallable { payload }, signedIn())
                .search("dune")
            assertTrue(result.isFailure)
        }
    }

    @Test
    fun `failures become Result failure`() = runTest {
        val errors = listOf(
            IOException("net"),
            RuntimeException("resource-exhausted"),
            TimeoutCancellationException::class.java.simpleName.let { IllegalStateException(it) }
        )
        for (error in errors) {
            val result = CallableMovieMetadataSource(FakeCallable { throw error }, signedIn())
                .search("dune")
            assertTrue(result.exceptionOrNull() === error)
        }
    }

    @Test
    fun `cancellation is rethrown`() = runTest {
        val source = CallableMovieMetadataSource(
            FakeCallable { throw CancellationException("cancel") },
            signedIn()
        )
        try {
            source.search("dune")
            fail("expected CancellationException")
        } catch (expected: CancellationException) {
            assertEquals("cancel", expected.message)
        }
    }

    @Test
    fun `queries outside 2 to 200 after trim do not call`() = runTest {
        val callable = FakeCallable { items() }
        val source = CallableMovieMetadataSource(callable, signedIn())

        assertEquals(emptyList<MovieMetadata>(), source.search(" a ").getOrThrow())
        assertEquals(emptyList<MovieMetadata>(), source.search("a".repeat(201)).getOrThrow())
        assertTrue(callable.queries.isEmpty())
        source.search("a".repeat(200))
        assertEquals(1, callable.queries.size)
    }
}
