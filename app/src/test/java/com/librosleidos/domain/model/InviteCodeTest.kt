package com.librosleidos.domain.model

import com.librosleidos.domain.port.CrockfordInviteCodeGenerator
import java.time.Duration
import java.time.Instant
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec shared-book-lists "Invite Codes"; design P1, D14: 12 Crockford base32 characters, 7 days and 10 uses by default. */
class InviteCodeTest {

    private val alphabet = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    private val now = Instant.parse("2026-01-01T00:00:00Z")
    private val skew = Duration.ofMinutes(1)

    @Test
    fun aCodeHasTwelveCharactersFromTheCrockfordAlphabetOnly() {
        val generator = CrockfordInviteCodeGenerator(Random(7))
        repeat(200) {
            val code = generator.newCode()
            assertEquals(12, code.length)
            assertTrue(code, code.all { it in alphabet })
        }
    }

    @Test
    fun theRandomSourceIsInjectedSoTheSameSeedGivesTheSameCode() {
        assertEquals(
            CrockfordInviteCodeGenerator(Random(1)).newCode(),
            CrockfordInviteCodeGenerator(Random(1)).newCode()
        )
        assertNotEquals(
            CrockfordInviteCodeGenerator(Random(1)).newCode(),
            CrockfordInviteCodeGenerator(Random(2)).newCode()
        )
    }

    @Test
    fun everyAlphabetSymbolIsReachable() {
        val seen = mutableSetOf<Char>()
        val generator = CrockfordInviteCodeGenerator(Random(3))
        repeat(200) { seen += generator.newCode().toSet() }
        assertEquals(alphabet.toSet(), seen)
    }

    @Test
    fun anInviteDefaultsToSevenDaysMinusTheClockSkewMarginAndTenUses() {
        val invite = Invite.issue("CODE", "l1", now)

        assertEquals(now.plus(Duration.ofDays(7)).minus(skew), invite.expiresAt)
        assertEquals(10, invite.maxUses)
        assertEquals(0, invite.uses)
        assertEquals("l1", invite.listId)
    }

    @Test
    fun customLimitsWithinTheMaximumsAreKept() {
        val invite = Invite.issue("CODE", "l1", now, maxUses = 1, validity = Duration.ofDays(1))

        assertEquals(1, invite.maxUses)
        assertEquals(now.plus(Duration.ofDays(1)), invite.expiresAt)
    }

    @Test
    fun limitsAboveTheMaximumsAreClamped() {
        val invite = Invite.issue("CODE", "l1", now, maxUses = 51, validity = Duration.ofDays(8))

        assertEquals(50, invite.maxUses)
        assertEquals(now.plus(Duration.ofDays(7)).minus(skew), invite.expiresAt)
    }

    @Test
    fun limitsBelowTheMinimumAreRaisedToOneUse() {
        assertEquals(1, Invite.issue("CODE", "l1", now, maxUses = 0).maxUses)
    }
}
