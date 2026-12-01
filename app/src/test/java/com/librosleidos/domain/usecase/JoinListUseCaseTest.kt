package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Member
import com.librosleidos.domain.port.JoinResult
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec shared-book-lists "Invite Codes" and "Offline Behavior of Lists"; design D13. */
class JoinListUseCaseTest {
    private val now = Instant.parse("2026-03-01T10:00:00Z")
    private val bob = Member("bob", "Bob")
    private val repository = FakeInviteRepository()
    private val useCase = JoinListUseCase(repository) { now }

    @Test
    fun aValidCodeJoinsTheListOfTheInvite() = runTest {
        repository.joinResult = JoinResult.Joined("l1")

        assertEquals(JoinResult.Joined("l1"), useCase("ABCDEFGH2345", bob))
        assertEquals(listOf(Triple("ABCDEFGH2345", bob, now)), repository.joins)
    }

    @Test
    fun theCodeIsNormalizedLikeCrockfordBase32() = runTest {
        useCase("  abcd-efgh 2345 ", bob)
        useCase("1l0oABCDEFGH", bob)

        assertEquals(listOf("ABCDEFGH2345", "1100ABCDEFGH"), repository.joins.map { it.first })
    }

    @Test
    fun aMalformedCodeFailsWithoutReachingTheServer() = runTest {
        listOf("", "ABC", "ABCDEFGH23456", "ABCDEFGH234U", "ABCDEFGH23!5").forEach {
            assertEquals(it, JoinResult.MalformedCode, useCase(it, bob))
        }
        assertEquals(emptyList<Any>(), repository.joins)
    }

    @Test
    fun everyFailureOfTheRepositoryIsPassedThroughUnchanged() = runTest {
        listOf(
            JoinResult.UnknownCode,
            JoinResult.Expired,
            JoinResult.Exhausted,
            JoinResult.NoLongerValid,
            JoinResult.NeedsConnection,
            JoinResult.AlreadyMember("l1")
        ).forEach {
            repository.joinResult = it
            assertEquals(it, useCase("ABCDEFGH2345", bob))
        }
    }
}
