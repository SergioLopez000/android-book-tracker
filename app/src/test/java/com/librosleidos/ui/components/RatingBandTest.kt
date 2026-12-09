package com.librosleidos.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Task 1.2 (design D8). Spec: rating-scale "Rating Band Badge" — scenario
 * "Band boundaries" (1 and 4 low, 5 and 7 mid, 8 and 10 high).
 */
class RatingBandTest {

    @Test
    fun boundaries_mapToTheirBands() {
        assertEquals(RatingBand.LOW, ratingBand(1))
        assertEquals(RatingBand.LOW, ratingBand(4))
        assertEquals(RatingBand.MID, ratingBand(5))
        assertEquals(RatingBand.MID, ratingBand(7))
        assertEquals(RatingBand.HIGH, ratingBand(8))
        assertEquals(RatingBand.HIGH, ratingBand(10))
    }

    @Test
    fun everyValueOneToTen_hasExactlyTheExpectedBand() {
        val expected =
            List(4) { RatingBand.LOW } + List(3) { RatingBand.MID } + List(3) { RatingBand.HIGH }

        assertEquals(expected, (1..10).map { ratingBand(it) })
    }

    @Test
    fun outOfRange_throws() {
        assertThrows(IllegalArgumentException::class.java) { ratingBand(0) }
        assertThrows(IllegalArgumentException::class.java) { ratingBand(11) }
    }
}
