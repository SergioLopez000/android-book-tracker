package com.librosleidos.domain.model

/**
 * A book rating, an integer from 1 to 10 inclusive (design D1, spec
 * book-entry "Validate 1–10 Rating"). Fractions are not representable.
 *
 * Validated at construction so an invalid `Rating` can never exist once
 * constructed: an out-of-range value throws [IllegalArgumentException].
 * Callers that accept raw, possibly-invalid input (e.g.
 * [com.librosleidos.domain.usecase.SaveBookUseCase]) check the value
 * against [MIN]..[MAX] first and turn it into a domain-level rejection, so
 * they never build an invalid one. A book without a rating has no `Rating`
 * at all (`Book.rating == null`).
 */
@JvmInline
value class Rating(val value: Int) {

    init {
        require(value in MIN..MAX) {
            "Rating must be between $MIN and $MAX, was $value"
        }
    }

    companion object {
        const val MIN = 1
        const val MAX = 10
    }
}
