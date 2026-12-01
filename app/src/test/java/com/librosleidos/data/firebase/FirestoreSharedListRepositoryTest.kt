package com.librosleidos.data.firebase

import app.cash.turbine.test
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import com.librosleidos.domain.usecase.LeaveOrRemoveMemberUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Specs shared-book-lists "Create List", "Remove Member", "Delete List"; design D7, D8. */
class FirestoreSharedListRepositoryTest {

    private val remote = FakeListsRemote()
    private val repository = FirestoreSharedListRepository(remote, FakeBooksRemote(), "me")
    private val me = Member("me", "Me")
    private val other = Member("other", "Other")

    @Test
    fun `observes only the lists the user is a member of`() = runTest {
        remote.seedList(SharedList("l1", "Club"), listOf(me, other))
        remote.seedList(SharedList("l2", "Foreign"), listOf(other))

        repository.observeLists().test {
            assertEquals(listOf(SharedList("l1", "Club")), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `create writes the list and the creator member together`() = runTest {
        repository.createList(SharedList("l1", "Club"), me)

        assertEquals(listOf(SharedList("l1", "Club") to me), remote.created)
    }

    @Test
    fun `create needs a connection`() = runTest {
        remote.online = false

        val failure = runCatching {
            repository.createList(SharedList("l1", "Club"), me)
        }.exceptionOrNull()

        assertTrue(failure is NeedsConnectionException)
        assertTrue(remote.created.isEmpty())
    }

    @Test
    fun `removing a member deletes only that member entry`() = runTest {
        remote.seedList(SharedList("l1", "Club"), listOf(me, other))

        repository.removeMember("l1", "other")

        assertEquals(listOf(listOf(FakeListsRemote.memberPath("l1", "other"))), remote.batches)
    }

    @Test
    fun `the last member leaving runs the cascade`() = runTest {
        remote.seedList(SharedList("l1", "Club"), listOf(me), books = 1)

        LeaveOrRemoveMemberUseCase(repository)("l1", "me")

        assertFalse(remote.hasDocument("lists/l1"))
        assertFalse(remote.hasDocument("lists/l1/books/book1"))
    }

    @Test
    fun `two concurrent leaves leave an orphan list that nobody can reach`() = runTest {
        // Both members read "someone else remains" before either deletes: the accepted orphan (design D8).
        remote.seedList(SharedList("l1", "Club"), listOf(me, other))
        val staleMembers = repository.members("l1")
        assertEquals(2, staleMembers.size)

        repository.removeMember("l1", "me")
        repository.removeMember("l1", "other")

        assertTrue(remote.hasDocument("lists/l1"))
        repository.observeLists().test {
            assertEquals(emptyList<SharedList>(), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
