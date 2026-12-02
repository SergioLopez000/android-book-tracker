package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Invite
import com.librosleidos.domain.port.InviteCodeGenerator
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Spec shared-book-lists "Invite Codes"; design D14 and P1: 7 days and 10 uses by default, collisions retry. */
class CreateInviteUseCaseTest {
    private val now = Instant.parse("2026-03-01T10:00:00Z")
    private val skew = Duration.ofMinutes(1)
    private val repository = FakeInviteRepository()

    private fun codes(vararg codes: String) = object : InviteCodeGenerator {
        private val queue = ArrayDeque(codes.toList())
        override fun newCode(): String = queue.removeFirst()
    }

    private fun useCase(generator: InviteCodeGenerator) =
        CreateInviteUseCase(repository, generator) { now }

    @Test
    fun createsAnInviteWithTheDefaultsOfSevenDaysAndTenUses() = runTest {
        val invite = useCase(codes("AAAAAAAAAAAA"))("l1")

        assertEquals(
            Invite(
                "AAAAAAAAAAAA",
                "l1",
                now.plus(Duration.ofDays(7)).minus(skew),
                maxUses = 10,
                uses = 0
            ),
            invite
        )
        assertEquals(listOf(invite), repository.created)
    }

    @Test
    fun acceptsACustomValidityAndUseCountWithinTheLimits() = runTest {
        val invite =
            useCase(codes("BBBBBBBBBBBB"))("l1", maxUses = 3, validity = Duration.ofDays(2))

        assertEquals(now.plus(Duration.ofDays(2)), invite.expiresAt)
        assertEquals(3, invite.maxUses)
    }

    @Test
    fun clampsALimitBeyondWhatTheRulesAllow() = runTest {
        val invite =
            useCase(codes("CCCCCCCCCCCC"))("l1", maxUses = 500, validity = Duration.ofDays(30))

        assertEquals(50, invite.maxUses)
        assertEquals(now.plus(Duration.ofDays(7)).minus(skew), invite.expiresAt)
    }

    @Test
    fun aCodeCollisionRetriesWithAFreshCode() = runTest {
        repository.taken += "AAAAAAAAAAAA"

        val invite = useCase(codes("AAAAAAAAAAAA", "DDDDDDDDDDDD"))("l1")

        assertEquals("DDDDDDDDDDDD", invite.code)
        assertEquals(listOf("DDDDDDDDDDDD"), repository.created.map { it.code })
    }

    @Test
    fun givesUpAfterFiveCollisions() = runTest {
        repository.taken += "AAAAAAAAAAAA"

        assertThrows(IllegalStateException::class.java) {
            kotlinx.coroutines.runBlocking { useCase(codes(*Array(5) { "AAAAAAAAAAAA" }))("l1") }
        }
        assertEquals(emptyList<Invite>(), repository.created)
    }
}
