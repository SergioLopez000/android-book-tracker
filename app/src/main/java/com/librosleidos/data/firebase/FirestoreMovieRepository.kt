package com.librosleidos.data.firebase

import android.util.Log
import com.librosleidos.domain.model.Movie
import com.librosleidos.domain.port.MovieRepository

/**
 * [MovieRepository] over one Firestore collection, `users/{uid}/movies` for the
 * personal movies (movies-section design D5, D6): the movie
 * [FirestoreEntryRepository], with the same listener, client-side filter and
 * fire-and-forget writes as books. A stored rating outside 1..10 skips the movie.
 */
@Suppress("FunctionName", "FunctionNaming")
fun FirestoreMovieRepository(
    remote: EntriesRemote<MovieDto>,
    collection: String,
    onWriteFailed: (id: String, error: Throwable) -> Unit = ::logMovieWriteFailure
): MovieRepository = FirestoreEntryRepository(
    remote = remote,
    collection = collection,
    toDto = Movie::toDto,
    toDomain = { dto, id -> dto.toDomain(id) },
    onWriteFailed = onWriteFailed
)

/** The real movies remote: [FirestoreEntriesRemote] with [MovieCodec]. */
@Suppress("FunctionName", "FunctionNaming")
fun FirestoreMoviesRemote(store: PersistentFirestore): EntriesRemote<MovieDto> =
    FirestoreEntriesRemote(store, MovieCodec, tag = "FirestoreMoviesRemote")

private fun logMovieWriteFailure(id: String, error: Throwable) {
    Log.w("FirestoreMovieRepository", "Write of movie $id was rejected", error)
}
