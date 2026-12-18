package com.librosleidos.domain.model

/**
 * Query length bounds of the metadata lookups. They must equal the server bounds of the
 * metadata callables (QUERY_MIN_LENGTH and QUERY_MAX_LENGTH in functions/src/config.js);
 * MetadataQueryBoundsContractTest fails when the two sides drift.
 */
object MetadataQueryBounds {
    const val MIN_LENGTH = 2
    const val MAX_LENGTH = 200

    /** Accepted query lengths, both bounds inclusive. */
    val RANGE: IntRange = MIN_LENGTH..MAX_LENGTH
}
