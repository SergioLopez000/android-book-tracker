package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Member
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec shared-book-lists "Remove Member" and "Delete List"; design D8: no list is ever left without members. */
class LeaveOrRemoveMemberUseCaseTest {

    private val ana = Member("ana", "Ana")
    private val bob = Member("bob", "Bob")

    private suspend fun run(members: List<Member>, uid: String): List<String> {
        val repository = FakeSharedListRepository(members)
        LeaveOrRemoveMemberUseCase(repository)("l1", uid)
        return repository.calls
    }

    @Test
    fun leavingWithOtherMembersLeftRemovesOnlyTheOwnEntry() = runTest {
        assertEquals(listOf("removeMember:l1:bob"), run(listOf(ana, bob), "bob"))
    }

    @Test
    fun removingAnotherMemberRemovesOnlyThatEntry() = runTest {
        assertEquals(listOf("removeMember:l1:ana"), run(listOf(ana, bob), "ana"))
    }

    @Test
    fun theLastMemberLeavingRunsTheListCascade() = runTest {
        assertEquals(listOf("deleteList:l1"), run(listOf(bob), "bob"))
    }

    @Test
    fun removingTheLastRemainingMemberRunsTheListCascade() = runTest {
        assertEquals(listOf("deleteList:l1"), run(listOf(ana), "ana"))
    }

    @Test
    fun removingAnUnknownUidNeverDeletesTheList() = runTest {
        assertEquals(listOf("removeMember:l1:zed"), run(listOf(ana), "zed"))
    }
}
