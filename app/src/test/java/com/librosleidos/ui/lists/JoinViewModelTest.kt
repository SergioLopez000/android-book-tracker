package com.librosleidos.ui.lists

import com.librosleidos.data.firebase.NeedsConnectionException
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.port.JoinResult
import com.librosleidos.domain.usecase.FakeInviteRepository
import com.librosleidos.domain.usecase.JoinListUseCase
import com.librosleidos.ui.MainDispatcherRule
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** Spec shared-book-lists "Invite Codes": join input validation and one distinct message per failure. */
class JoinViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val me = Member("u1", "Reader u1")
    private val repository = FakeInviteRepository()

    private fun viewModel() = JoinViewModel(
        join = JoinListUseCase(repository) { Instant.parse("2026-03-01T10:00:00Z") },
        currentMember = { me }
    )

    private fun JoinViewModel.joinWith(code: String): JoinUiState {
        onCodeChanged(code)
        onJoin()
        return uiState.value
    }

    @Test
    fun `a valid code joins the list and reports it for navigation`() {
        repository.joinResult = JoinResult.Joined("l7")

        val state = viewModel().joinWith("ABCDEFGH2345")

        assertEquals("l7", state.joinedListId)
        assertEquals("ABCDEFGH2345", repository.joins.single().first)
        assertEquals(me, repository.joins.single().second)
        assertFalse(state.isJoining)
        assertNull(state.message)
    }

    @Test
    fun `already being a member counts as success and opens the list`() {
        repository.joinResult = JoinResult.AlreadyMember("l3")

        assertEquals("l3", viewModel().joinWith("ABCDEFGH2345").joinedListId)
    }

    @Test
    fun `lowercase, grouped and confusable characters are normalized before joining`() {
        viewModel().joinWith("abcd-efgh-2345")
        viewModel().joinWith("Ioab cdef gh23")

        assertEquals("ABCDEFGH2345", repository.joins[0].first)
        assertEquals("10ABCDEFGH23", repository.joins[1].first)
    }

    @Test
    fun `eleven or thirteen characters are rejected without asking the server`() {
        val vm = viewModel()

        assertEquals(ListsMessages.INVITE_MALFORMED, vm.joinWith("ABCDEFGH234").message)
        assertEquals(ListsMessages.INVITE_MALFORMED, vm.joinWith("ABCDEFGH23456").message)
        assertEquals(ListsMessages.INVITE_MALFORMED, vm.joinWith("ABCDEFGH234U").message)
        assertEquals(emptyList<Any>(), repository.joins)
        assertNull(vm.uiState.value.joinedListId)
    }

    @Test
    fun `every failure has its own message`() {
        val messages = mapOf(
            JoinResult.UnknownCode to ListsMessages.INVITE_UNKNOWN,
            JoinResult.Expired to ListsMessages.INVITE_EXPIRED,
            JoinResult.Exhausted to ListsMessages.INVITE_EXHAUSTED,
            JoinResult.NoLongerValid to "This invite is no longer valid",
            JoinResult.NeedsConnection to "Joining needs a connection"
        )
        messages.forEach { (result, message) ->
            repository.joinResult = result
            val state = viewModel().joinWith("ABCDEFGH2345")
            assertEquals(message, state.message)
            assertNull(state.joinedListId)
        }
        assertEquals(messages.size, messages.values.toSet().size)
    }

    @Test
    fun `editing the code clears the previous message`() {
        val vm = viewModel()
        vm.joinWith("short")

        vm.onCodeChanged("shorte")

        assertNull(vm.uiState.value.message)
    }

    @Test
    fun `unexpected errors show a message instead of crashing`() {
        repository.failure = NeedsConnectionException()
        assertEquals("Joining needs a connection", viewModel().joinWith("ABCDEFGH2345").message)

        repository.failure = IllegalStateException("boom")
        assertEquals(ListsMessages.GENERIC_ERROR, viewModel().joinWith("ABCDEFGH2345").message)
    }
}
