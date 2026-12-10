package com.librosleidos.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Task 2.1.1 (design D1): [Rating] enforces the 1..10 integer invariant at
 * construction; fractions are not representable (`Int` parameter).
 * Spec: book-entry "Validate 1–10 Rating" (Boundary values accepted,
 * Out-of-range value rejected).
 */
class RatingTest {

    @Test
    fun `accepts the boundaries and a value inside the range`() {
        assertEquals(1, Rating(1).value)
        assertEquals(7, Rating(7).value)
        assertEquals(10, Rating(10).value)
    }

    @Test
    fun `rejects zero`() {
        assertThrows(IllegalArgumentException::class.java) { Rating(0) }
    }

    @Test
    fun `rejects eleven`() {
        assertThrows(IllegalArgumentException::class.java) { Rating(11) }
    }

    @Test
    fun `rejects a negative value`() {
        assertThrows(IllegalArgumentException::class.java) { Rating(-1) }
    }
}
