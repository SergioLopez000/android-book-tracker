package com.librosleidos.data.firebase

import com.librosleidos.domain.model.AuthState
import com.librosleidos.domain.model.Invite
import com.librosleidos.domain.model.Member
import com.librosleidos.domain.port.JoinResult
import com.librosleidos.domain.usecase.FakeInviteRepository
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Design D5 for invites: calls go to the repository of the user signed in right now. */
class UidScopedInviteRepositoryTest {

    private val auth = MutableStateFlow<AuthState>(AuthState.SignedOut)
    private val scoped = mutableMapOf<String, FakeInviteRepository>()
    private val repository = UidScopedInviteRepository(auth) { uid ->
        scoped.getOrPut(uid) { FakeInviteRepository() }
    }
    private val invite = Invite("ABCDEFGH2345", "l1", Instant.EPOCH, 10)

    @Test
    fun `calls go to the signed in user`() = runTest {
        auth.value = AuthState.SignedIn("u1")
        repository.create(invite)
        auth.value = AuthState.SignedIn("u2")
        val result = repository.join("ABCDEFGH2345", Member("u2", "Two"), Instant.EPOCH)

        assertEquals(listOf(invite), scoped.getValue("u1").created)
        assertEquals(JoinResult.Joined("l1"), result)
        assertEquals(1, scoped.getValue("u2").joins.size)
    }

    @Test
    fun `signed out the calls fail`() = runTest {
        val failure = runCatching { repository.codeExists("X") }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
    }
}
