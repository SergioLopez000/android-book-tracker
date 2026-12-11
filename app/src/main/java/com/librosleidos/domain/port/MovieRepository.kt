package com.librosleidos.domain.port

import com.librosleidos.domain.model.Movie

/**
 * Persistence port for [Movie]s, the movie [EntryRepository] (movies-section
 * design D4). `fromEpochDay` bounds the date watched.
 */
typealias MovieRepository = EntryRepository<Movie>
