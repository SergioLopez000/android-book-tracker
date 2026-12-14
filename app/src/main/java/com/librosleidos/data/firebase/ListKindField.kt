package com.librosleidos.data.firebase

import com.librosleidos.domain.model.ListKind
import com.librosleidos.domain.model.SharedList

/**
 * The `kind` field of `lists/{listId}` (movies-section design D8, D9), pure so the mapping is JVM-testable.
 * Every new list stores "books" or "movies"; an absent field is a list created before movies, so a book
 * list. Any other value (a kind from a future version) maps to `null` and the list is not shown.
 */
object ListKindField {
    const val KEY = "kind"

    fun encode(kind: ListKind): String = when (kind) {
        ListKind.BOOKS -> "books"
        ListKind.MOVIES -> "movies"
    }

    fun decode(stored: Any?): ListKind? = when (stored) {
        null, "books" -> ListKind.BOOKS
        "movies" -> ListKind.MOVIES
        else -> null
    }
}

/** The list named [name] with the stored [kind], or `null` when the name is missing or the kind unknown. */
fun sharedListOrNull(id: String, name: String?, kind: Any?): SharedList? {
    if (name == null) return null
    return ListKindField.decode(kind)?.let { SharedList(id, name, it) }
}
