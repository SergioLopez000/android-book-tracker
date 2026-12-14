package com.librosleidos.domain.model

/**
 * What a list holds (movies-section design D9, spec shared-book-lists "List Kind"): only books or only
 * movies. Chosen at creation and never changed; a list stored without a kind is a book list.
 */
enum class ListKind { BOOKS, MOVIES }
