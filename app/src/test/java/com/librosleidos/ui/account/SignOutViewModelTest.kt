package com.librosleidos.ui.account

import com.librosleidos.domain.usecase.SignOutResult
import com.librosleidos.ui.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * [SignOutViewModel] (spec user-auth "Sign-Out Clears Local Cache"; design P4):
 * no warning when everything is synced, a warning the user must confirm when
 * writes are pending, cancel keeps the session.
 */
class SignOutViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val requests = mutableListOf<Boolean>()
    private var gate: CompletableDeferred<Unit>? = null
    private var result: SignOutResult = SignOutResult.Done

    private val viewModel = SignOutViewModel { confirmed ->
        requests += confirmed
        gate?.await()
        result
    }

    @Test
    fun `everything synced signs out with no warning`() {
        viewModel.onSignOutRequested()

        assertEquals(listOf(false), requests)
        assertEquals(SignOutUiState(), viewModel.uiState.value)
    }

    @Test
    fun `unsynced writes show the warning until the user confirms`() {
        result = SignOutResult.PendingWritesWouldBeLost
        viewModel.onSignOutRequested()
        assertEquals(SignOutUiState(showWarning = true), viewModel.uiState.value)

        result = SignOutResult.Done
        viewModel.onSignOutConfirmed()

        assertEquals(listOf(false, true), requests)
        assertEquals(SignOutUiState(), viewModel.uiState.value)
    }

    @Test
    fun `cancelling the warning keeps the session`() {
        result = SignOutResult.PendingWritesWouldBeLost
        viewModel.onSignOutRequested()

        viewModel.onSignOutCancelled()

        assertEquals(SignOutUiState(), viewModel.uiState.value)
        assertEquals(listOf(false), requests)
    }

    @Test
    fun `a failure is reported and a retry clears it`() {
        result = SignOutResult.Failed(IllegalStateException("clear failed"))
        viewModel.onSignOutRequested()
        assertEquals(SignOutUiState(failed = true), viewModel.uiState.value)

        result = SignOutResult.Done
        viewModel.onSignOutRequested()

        assertEquals(SignOutUiState(), viewModel.uiState.value)
    }

    @Test
    fun `a second request while one is running is ignored`() {
        gate = CompletableDeferred()

        viewModel.onSignOutRequested()
        viewModel.onSignOutRequested()
        assertEquals(SignOutUiState(isWorking = true), viewModel.uiState.value)
        gate?.complete(Unit)

        assertEquals(listOf(false), requests)
    }
}
