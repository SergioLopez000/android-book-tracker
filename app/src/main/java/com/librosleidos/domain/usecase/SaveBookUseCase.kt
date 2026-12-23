package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Rating
import com.librosleidos.domain.port.BookRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/**
 * Validates and persists a new or edited book (design: SaveBookUseCase).
 * Spec: "Add Book Manually", book-entry "Optional Rating" and "Validate
 * 1–10 Rating" (design D2), "Edit Existing Book", "Allow Duplicate Titles"
 * (duplicate title/author is never checked, so it never blocks a save).
 *
 * Takes a raw [SaveBookRequest] rather than a [Book] because `Book.rating`
 * is a [Rating] — a type that cannot represent an invalid value — so this
 * use case is the one place that turns a raw, possibly-invalid `Int?`
 * rating into either a persisted [Book] or a [SaveBookRejection]. A `null`
 * rating is valid and saves the book unrated.
 *
 * A new book gets its id from [newId] (design D2: a UUID string generated on
 * the client, valid offline, injectable for deterministic tests); an edit
 * keeps the id it came with.
 *
 * want-to-read design D5 (spec book-entry "Book Status", shared-book-lists
 * "Only Finished Entries in Lists"): rejections run in the order title,
 * status rules ([SaveBookRejection.WISHLIST_NOT_ALLOWED] when built with
 * `allowWishlist = false`, the list forms; then
 * [SaveBookRejection.WISHLIST_HAS_FINISHED_FIELDS]), rating,
 * [SaveBookRejection.MISSING_DATE_FINISHED], future date in [clock]. A
 * rejected request persists nothing. A wishlist book keeps the request's
 * `addedAt` and stores a blank comment as `""`; a finished book never keeps
 * an `addedAt` (see [normalizedReview], [normalizedAddedAt]).
 */
class SaveBookUseCase(
    private val repository: BookRepository,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val clock: Clock = Clock.systemDefaultZone(),
    private val allowWishlist: Boolean = true
) {

    suspend operator fun invoke(request: SaveBookRequest): SaveBookOutcome {
        val rejection = rejectionOf(request)
        if (rejection != null) return SaveBookOutcome.Rejected(rejection)

        val book = Book(
            id = request.id ?: newId(),
            title = request.title,
            author = request.author,
            coverUrl = request.coverUrl,
            rating = request.rating?.let(::Rating),
            review = normalizedReview(request.status, request.review),
            dateFinished = request.dateFinished,
            status = request.status,
            addedAt = normalizedAddedAt(request.status, request.addedAt)
        )
        repository.save(book)
        return SaveBookOutcome.Saved(book.id)
    }

    private fun rejectionOf(request: SaveBookRequest): SaveBookRejection? {
        val date = request.dateFinished
        return when {
            request.title.isBlank() -> SaveBookRejection.BLANK_TITLE

            request.status == EntryStatus.WISHLIST -> wishlistRejectionOf(request)

            request.rating != null && request.rating !in Rating.MIN..Rating.MAX ->
                SaveBookRejection.INVALID_RATING

            date == null -> SaveBookRejection.MISSING_DATE_FINISHED

            date.isAfter(LocalDate.now(clock)) -> SaveBookRejection.FUTURE_DATE_FINISHED

            else -> null
        }
    }

    /** A wishlist request has no rating or date (checked here), so it never reaches those checks. */
    private fun wishlistRejectionOf(request: SaveBookRequest): SaveBookRejection? = when {
        !allowWishlist -> SaveBookRejection.WISHLIST_NOT_ALLOWED

        hasFinishedFields(request.dateFinished, request.rating, request.review) ->
            SaveBookRejection.WISHLIST_HAS_FINISHED_FIELDS

        else -> null
    }
}

/**
 * Raw entry-form input for [SaveBookUseCase]. `rating` is a raw `Int?`
 * (not [Rating]): `null` means unrated (spec: book-entry "Optional Rating"),
 * and an out-of-range value is rejected as [SaveBookRejection.INVALID_RATING].
 * [status] is the closed [EntryStatus] enum (want-to-read D1, S2), so no
 * undefined status can be requested; [dateFinished] is `null` only on a
 * wishlist request; [addedAt] is system metadata, never user input (D5).
 */
data class SaveBookRequest(
    val id: String? = null,
    val title: String,
    val author: String,
    val coverUrl: String? = null,
    val rating: Int?,
    val review: String = "",
    val dateFinished: LocalDate?,
    val status: EntryStatus = EntryStatus.FINISHED,
    val addedAt: Instant? = null
)

sealed interface SaveBookOutcome {
    data class Saved(val id: String) : SaveBookOutcome
    data class Rejected(val reason: SaveBookRejection) : SaveBookOutcome
}

enum class SaveBookRejection {
    BLANK_TITLE,
    INVALID_RATING,
    FUTURE_DATE_FINISHED,
    MISSING_DATE_FINISHED,
    WISHLIST_HAS_FINISHED_FIELDS,
    WISHLIST_NOT_ALLOWED
}
