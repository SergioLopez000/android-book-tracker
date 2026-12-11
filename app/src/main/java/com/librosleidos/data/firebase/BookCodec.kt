package com.librosleidos.data.firebase

/**
 * The [EntryCodec] of books (movies-section design D5): wraps the field
 * mapping of `BookMapper` ([toBookDto], [toFields]), unchanged.
 */
object BookCodec : EntryCodec<BookDto> {
    override fun decode(fields: Map<String, Any?>): BookDto? = fields.toBookDto()

    override fun encode(dto: BookDto, updatedAt: Any): Map<String, Any?> =
        dto.toFields(updatedAt = updatedAt)
}
