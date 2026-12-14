package com.librosleidos.ui.lists

import com.librosleidos.domain.model.Book
import com.librosleidos.domain.model.LoggedEntry

/**
 * Texts and tags of one kind of list detail (movies-section design D15). [row] below shows the entry
 * itself; the screen owns the click and the [entryTag] of each row.
 */
data class ListDetailCopy<T : LoggedEntry>(
    val addLabel: String,
    val addTag: String,
    val copyLabel: String,
    val copyDialogTitle: String,
    val nothingToCopy: String,
    val searchEmpty: String,
    val entryTag: (String) -> String,
    val copyLine: (T) -> String
)

/** The book list detail copy: today's texts and `list_detail_book_*` tags. */
val BookListDetailCopy = ListDetailCopy<Book>(
    addLabel = "Add book",
    addTag = ListsTags.ADD_BOOK_BUTTON,
    copyLabel = "Copy from my books",
    copyDialogTitle = "Copy a book into this list",
    nothingToCopy = "You have no books to copy.",
    searchEmpty = "No books match your search.",
    entryTag = ListsTags::book,
    copyLine = { "${it.title} - ${it.author}" }
)
