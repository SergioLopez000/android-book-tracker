package com.librosleidos.data.remote

import com.librosleidos.domain.model.AuthResult
import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.BookMetadata
import com.librosleidos.domain.port.AuthGateway
import com.librosleidos.domain.usecase.SearchBookMetadataUseCase
import com.librosleidos.ui.auth.FakeAuthGateway
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CallableMetadataSourceTest {

    private class FakeMetadataCallable(private val responder: suspend (String) -> Any?) :
        MetadataCallable {
        val queries = mutableListOf<String>()

        override suspend fun call(query: String): Any? {
            queries += query
            return responder(query)
        }
    }

    private class ProxyCallableException(val code: String, message: String = code) :
        RuntimeException(message)

    private fun signedInAuth() = FakeAuthGateway(initialState = AuthState.SignedIn("uid-1"))
    private fun signedOutAuth() = FakeAuthGateway(initialState = AuthState.SignedOut)

    @Test
    fun `signed-in user maps callable items to BookMetadata`() = runTest {
        val callable = FakeMetadataCallable {
            mapOf(
                "items" to listOf(
                    mapOf(
                        "title" to "Dune",
                        "author" to "Frank Herbert",
                        "coverUrl" to "https://books.google.com/books/content?id=1"
                    )
                )
            )
        }
        val source = CallableMetadataSource(callable, signedInAuth())

        val result = source.search("dune")

        assertEquals(
            listOf(
                BookMetadata(
                    title = "Dune",
                    author = "Frank Herbert",
                    coverUrl = "https://books.google.com/books/content?id=1"
                )
            ),
            result.getOrThrow()
        )
        assertEquals(listOf("dune"), callable.queries)
    }

    @Test
    fun `signed-out user returns empty list and never invokes callable`() = runTest {
        val callable = FakeMetadataCallable { error("Callable must not be called when signed out") }
        val source = CallableMetadataSource(callable, signedOutAuth())

        val result = source.search("dune")

        assertEquals(emptyList<BookMetadata>(), result.getOrThrow())
        assertTrue(callable.queries.isEmpty())
    }

    @Test
    fun `maps missing author, drops non-https coverUrl and skips titleless items`() = runTest {
        val callable = FakeMetadataCallable {
            mapOf(
                "items" to listOf(
                    mapOf("title" to "Untitled Author"),
                    mapOf(
                        "title" to "Http Cover",
                        "author" to "Author A",
                        "coverUrl" to "http://books.google.com/cover.jpg"
                    ),
                    mapOf(
                        "title" to "Javascript Cover",
                        "author" to "Author B",
                        "coverUrl" to "javascript:alert(1)"
                    ),
                    mapOf("author" to "No Title"),
                    mapOf("title" to "   ", "author" to "Blank Title"),
                    "not-a-map-entry"
                )
            )
        }
        val source = CallableMetadataSource(callable, signedInAuth())

        val items = source.search("books").getOrThrow()

        assertEquals(3, items.size)
        assertEquals("", items[0].author)
        assertNull(items[0].coverUrl)
        assertEquals("Http Cover", items[1].title)
        assertNull(items[1].coverUrl)
        assertEquals("Javascript Cover", items[2].title)
        assertNull(items[2].coverUrl)
    }

    @Test
    fun `malformed root payload or non-list items returns failure consistently`() = runTest {
        val badPayloads = listOf<Any?>(
            null,
            "not-a-map",
            42,
            listOf("unexpected-root-list"),
            emptyMap<String, Any?>(),
            mapOf("items" to "not-a-list"),
            mapOf("items" to null)
        )

        for (bad in badPayloads) {
            val source = CallableMetadataSource(FakeMetadataCallable { bad }, signedInAuth())
            val result = source.search("dune")
            assertTrue("Expected failure for payload: $bad", result.isFailure)
        }
    }

    @Test
    fun `callable, App Check, timeout and offline errors fail and degrade to empty`() = runTest {
        val controlledCodes = listOf(
            "unauthenticated",
            "invalid-argument",
            "resource-exhausted",
            "unavailable",
            "internal",
            "deadline-exceeded"
        )
        val failures = buildList<suspend () -> Any?> {
            controlledCodes.forEach { code ->
                add { throw ProxyCallableException(code) }
            }
            add { throw ProxyCallableException("unauthenticated", "App Check rejected") }
            add { throw IOException("Device offline") }
            add {
                withTimeout(10) {
                    delay(50)
                }
            }
        }

        for (failingCall in failures) {
            val source = CallableMetadataSource(
                FakeMetadataCallable { failingCall() },
                signedInAuth()
            )
            val directResult = source.search("dune")
            assertTrue(directResult.isFailure)

            val useCase = SearchBookMetadataUseCase(
                ChainedMetadataSource(
                    primary = CallableMetadataSource(
                        FakeMetadataCallable { mapOf("items" to emptyList<Any>()) },
                        signedInAuth()
                    ),
                    fallback = source
                )
            )
            assertEquals(emptyList<BookMetadata>(), useCase("dune"))
        }
    }

    @Test
    fun `CancellationException is rethrown rather than swallowed as Result failure`() = runTest {
        val cancellation = CancellationException("Parent coroutine cancelled")
        val cancellingSource = CallableMetadataSource(
            FakeMetadataCallable { throw cancellation },
            signedInAuth()
        )

        try {
            cancellingSource.search("dune")
            fail("Expected CancellationException to be rethrown")
        } catch (caught: CancellationException) {
            assertTrue(caught !is TimeoutCancellationException)
            assertEquals("Parent coroutine cancelled", caught.message)
        }
    }

    @Test
    fun `drops coverUrl with userinfo, uppercase scheme, missing host or overlong URL`() = runTest {
        val hostileUrls = listOf(
            "https://user:pass@books.google.com/cover.jpg",
            "https://books.google.com@evil.example/cover.jpg",
            "HTTPS://books.google.com/cover.jpg",
            "https:///cover.jpg",
            "https://",
            "https://bad host/cover.jpg",
            "://bad",
            "https://books.google.com/" + "a".repeat(2048)
        )
        val callable = FakeMetadataCallable {
            mapOf(
                "items" to hostileUrls.mapIndexed { idx, url ->
                    mapOf(
                        "title" to "Book $idx " + "t".repeat(310),
                        "author" to "a".repeat(310),
                        "coverUrl" to url
                    )
                }
            )
        }
        val source = CallableMetadataSource(callable, signedInAuth())

        val items = source.search("books").getOrThrow()

        assertEquals(hostileUrls.size, items.size)
        items.forEach { item ->
            assertNull("Expected hostile coverUrl dropped: ${item.coverUrl}", item.coverUrl)
            assertEquals(300, item.title.length)
            assertEquals(300, item.author.length)
        }
    }

    @Test
    fun `cancellation while waiting on authState rethrows CancellationException with zero calls`() =
        runTest {
            val neverAuth = object : AuthGateway {
                override val authState: Flow<AuthState> = flow { awaitCancellation() }
                override suspend fun signOut() = Unit
                override suspend fun signInWithEmail(email: String, password: String) =
                    AuthResult.Success
                override suspend fun register(email: String, password: String) = AuthResult.Success
                override suspend fun sendPasswordReset(email: String) = AuthResult.Success
                override suspend fun signInWithGoogle() = AuthResult.Success
            }
            val callable = FakeMetadataCallable { error("Should not be called") }
            val source = CallableMetadataSource(callable, neverAuth)
            var rethrown: CancellationException? = null

            val job = launch {
                try {
                    source.search("dune")
                } catch (cancelled: CancellationException) {
                    rethrown = cancelled
                    throw cancelled
                }
            }
            testScheduler.runCurrent()
            job.cancel(CancellationException("Auth wait cancelled"))
            testScheduler.runCurrent()

            assertEquals("Auth wait cancelled", rethrown?.message)
            assertTrue(callable.queries.isEmpty())
        }
}
