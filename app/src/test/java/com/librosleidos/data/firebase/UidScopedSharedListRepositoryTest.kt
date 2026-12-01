package com.librosleidos.data.firebase

import app.cash.turbine.test
import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Design D5 for lists: the repository follows the signed-in uid, so a user never sees another user's lists. */
class UidScopedSharedListRepositoryTest {

    private val remote = FakeListsRemote()
    private val auth = MutableStateFlow<AuthState>(AuthState.SignedOut)
    private val repository = UidScopedSharedListRepository(auth) { uid ->
        FirestoreSharedListRepository(remote, FakeBooksRemote(), uid)
    }
    private val club = SharedList("l1", "Club")

    @Test
    fun `signed out there are no lists`() = runTest {
        remote.seedList(club, listOf(Member("me", "Me")))

        repository.observeLists().test {
            assertTrue(awaitItem().isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `lists follow the signed in user`() = runTest {
        remote.seedList(club, listOf(Member("me", "Me")))
        auth.value = AuthState.SignedIn("me")

        repository.observeLists().test {
            assertEquals(listOf(club), awaitItem())
            auth.value = AuthState.SignedIn("someone-else")
            assertTrue(awaitItem().isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `writes need a signed in user`() = runTest {
        val failure = runCatching { repository.deleteList("l1") }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
    }
}
