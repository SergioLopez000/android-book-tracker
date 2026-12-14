package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.model.SharedList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec shared-book-lists "Create List": non-blank name of at most 100 characters; the creator is the first member. */
class CreateListUseCaseTest {

    private val repository = FakeSharedListRepository()
    private val creator = Member(uid = "u1", displayName = "Ana")
    private val useCase = CreateListUseCase(repository, newId = { "list-1" })

    @Test
    fun createsTheListWithATrimmedNameAndTheCreatorAsMember() = runTest {
        val outcome = useCase("  Club  ", creator)

        assertEquals(CreateListOutcome.Created("list-1"), outcome)
        assertEquals(listOf(SharedList("list-1", "Club") to creator), repository.created)
    }

    @Test
    fun createsAMovieListWithTheChosenKind() = runTest {
        assertEquals(CreateListOutcome.Created("list-1"), useCase("Club", ListKind.MOVIES, creator))

        assertEquals(
            listOf(SharedList("list-1", "Club", ListKind.MOVIES) to creator),
            repository.created
        )
    }

    @Test
    fun theCallWithoutAKindCreatesABookList() = runTest {
        useCase("Club", creator)
        useCase("Club", ListKind.BOOKS, creator)

        assertEquals(
            listOf(ListKind.BOOKS, ListKind.BOOKS),
            repository.created.map { it.first.kind }
        )
    }

    @Test
    fun aRejectedMovieListWritesNothing() = runTest {
        assertEquals(
            CreateListOutcome.Rejected(CreateListRejection.BLANK_NAME),
            useCase(" ", ListKind.MOVIES, creator)
        )
        assertEquals(emptyList<Any>(), repository.created)
    }

    @Test
    fun rejectsBlankNamesWithoutWriting() = runTest {
        assertEquals(
            CreateListOutcome.Rejected(CreateListRejection.BLANK_NAME),
            useCase("", creator)
        )
        assertEquals(
            CreateListOutcome.Rejected(CreateListRejection.BLANK_NAME),
            useCase("  \t ", creator)
        )
        assertEquals(emptyList<Any>(), repository.created)
    }

    @Test
    fun acceptsNamesOfExactlyTheLimitAndRejectsOneMore() = runTest {
        assertEquals(CreateListOutcome.Created("list-1"), useCase("a".repeat(100), creator))
        assertEquals(
            CreateListOutcome.Rejected(CreateListRejection.NAME_TOO_LONG),
            useCase("a".repeat(101), creator)
        )
        assertEquals(1, repository.created.size)
    }

    @Test
    fun measuresTheLimitAfterTrimming() = runTest {
        assertEquals(
            CreateListOutcome.Created("list-1"),
            useCase(" " + "a".repeat(100) + " ", creator)
        )
    }
}
