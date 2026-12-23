package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.model.filterAndSort
import com.librosleidos.domain.port.MovieRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * In-memory [MovieRepository] test double for the movie use-case tests
 * (movies-section task 3.3). It stores whatever movie it is given and counts
 * the saves, so a test can prove a rejected request persisted nothing.
 */
class FakeMovieRepository(seed: List<Movie> = emptyList()) : MovieRepository {

    private val movies = MutableStateFlow(seed)

    val stored: List<Movie> get() = movies.value

    var saveCount: Int = 0
        private set

    var lastRequestedMinRating: Int? = null
        private set

    var lastRequestedFromEpochDay: Long? = null
        private set

    var lastRequestedStatus: EntryStatus? = null
        private set

    override fun observe(
        sort: BookSort,
        minRating: Int?,
        fromEpochDay: Long?,
        status: EntryStatus
    ): Flow<List<Movie>> {
        lastRequestedMinRating = minRating
        lastRequestedFromEpochDay = fromEpochDay
        lastRequestedStatus = status
        return movies.map { current ->
            filterAndSort(current, sort, minRating, fromEpochDay, status)
        }
    }

    override suspend fun findById(id: String): Movie? = movies.value.find { it.id == id }

    override suspend fun save(entry: Movie) {
        saveCount++
        movies.value = movies.value.filter { it.id != entry.id } + entry
    }

    override suspend fun delete(id: String) {
        movies.value = movies.value.filter { it.id != id }
    }
}
