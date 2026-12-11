package com.librosleidos.domain.model

import java.time.LocalDate

/**
 * Test-only [LoggedEntry] (movies-section tasks 1.1.1, 1.3.1): the generic
 * filter, sort, search and adapters must work for any entry type, not only
 * [Book]. [searchFields] is a constructor parameter here so each test chooses
 * which fields are searchable.
 */
data class TestEntry(
    override val id: String,
    override val title: String,
    override val rating: Rating?,
    override val loggedOn: LocalDate,
    override val searchFields: List<String> = listOf(title)
) : LoggedEntry
