package com.librosleidos.domain.model

/**
 * Sort order for the book list (spec: "Sort Book List"), shared by every
 * [LoggedEntry] list (movies-section design D3).
 *
 * DATE_FINISHED_DESC: the entry's date (finished or watched), newest first.
 * RATING_DESC: highest rating first, unrated last.
 */
enum class BookSort {
    DATE_FINISHED_DESC,
    RATING_DESC
}
