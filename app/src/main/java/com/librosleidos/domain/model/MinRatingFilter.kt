package com.librosleidos.domain.model

/**
 * The three single-select minimum-rating options of the book list (design D3,
 * spec: "Filter by Minimum Rating"), on the 1–10 scale. [minimum] is the
 * lowest rating kept; `null` ([ALL], the default) keeps every book, rated or
 * not, while any minimum also hides unrated books (see [filterAndSort]).
 */
enum class MinRatingFilter(val minimum: Int?) {
    ALL(null),
    FIVE_PLUS(Minimums.FIVE_PLUS),
    EIGHT_PLUS(Minimums.EIGHT_PLUS);

    private object Minimums {
        const val FIVE_PLUS = 5
        const val EIGHT_PLUS = 8
    }
}
