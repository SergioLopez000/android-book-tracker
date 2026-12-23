package com.librosleidos.data.firebase

import com.google.firebase.Timestamp
import com.librosleidos.domain.model.EntryStatus
import java.time.Instant

/**
 * The `status` field of a stored book or movie (want-to-read design D7, D8; S11, S12), pure so the
 * mapping is JVM-testable, modelled on [ListKindField]. A finished entry is written without the field,
 * exactly as before the wishlist, so [encode] gives `null` for it; a wishlist entry stores "wishlist".
 * An absent or null field (every document written before the wishlist) and "finished" read as finished.
 * Any other value or type (a status from a future version, or a hand edit) maps to `null`, and the
 * document is skipped rather than shown in the wrong tab and later overwritten.
 */
object EntryStatusField {
    const val KEY = "status"

    fun encode(status: EntryStatus): String? = when (status) {
        EntryStatus.FINISHED -> null
        EntryStatus.WISHLIST -> "wishlist"
    }

    fun decode(stored: Any?): EntryStatus? = when (stored) {
        null, "finished" -> EntryStatus.FINISHED
        "wishlist" -> EntryStatus.WISHLIST
        else -> null
    }
}

/**
 * The `addedAt` field of a stored wishlist entry (want-to-read design D6, D7; S15), a Firestore
 * timestamp set by the server. Converted to and from [Instant] as `InviteMapper` does.
 */
object EntryAddedAtField {
    const val KEY = "addedAt"

    /**
     * The stored value of [addedAt], or [marker] (the server-timestamp marker also passed as
     * `updatedAt`) when the entry has none yet, so the server stamps it.
     */
    fun encode(addedAt: Instant?, marker: Any): Any =
        addedAt?.let { Timestamp(it.epochSecond, it.nano) } ?: marker

    /**
     * A stored timestamp as an [Instant]; anything else (absent, a pending server timestamp, a string,
     * a number) is "not yet known" and reads as `null`, so the entry is still shown.
     */
    fun decode(stored: Any?): Instant? = (stored as? Timestamp)?.toInstant()
}
