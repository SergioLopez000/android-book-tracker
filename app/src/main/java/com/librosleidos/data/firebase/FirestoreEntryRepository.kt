package com.librosleidos.data.firebase

import android.util.Log
import com.librosleidos.domain.model.BookSort
import com.librosleidos.domain.model.EntryStatus
import com.librosleidos.domain.model.LoggedEntry
import com.librosleidos.domain.model.filterAndSort
import com.librosleidos.domain.port.EntryRepository
import java.time.DateTimeException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * [EntryRepository] over one Firestore collection (design D1, D3, D4;
 * movies-section design D5). It reads the whole collection through a single
 * listener and delegates filtering and sorting to the pure `filterAndSort`, so
 * offline and online results match. Writes are fire-and-forget: [save] and
 * [delete] return at once, and a later rejection goes to [onWriteFailed] (the
 * entry id and the error) instead of throwing into a caller that has long
 * since moved on. A document whose [toDomain] throws [IllegalArgumentException]
 * (for example a stored rating outside the domain's range) is skipped alone.
 */
class FirestoreEntryRepository<T : LoggedEntry, D>(
    private val remote: EntriesRemote<D>,
    private val collection: String,
    private val toDto: (T) -> D,
    private val toDomain: (dto: D, id: String) -> T,
    private val onWriteFailed: (id: String, error: Throwable) -> Unit = ::logEntryWriteFailure
) : EntryRepository<T> {

    override fun observe(
        sort: BookSort,
        minRating: Int?,
        fromEpochDay: Long?,
        status: EntryStatus
    ): Flow<List<T>> = observeAll().map { all ->
        filterAndSort(all.filter { it.status == status }, sort, minRating, fromEpochDay)
    }

    override suspend fun findById(id: String): T? = observeAll().first().find { it.id == id }

    override suspend fun save(entry: T) =
        remote.set(collection, entry.id, toDto(entry)) { onWriteFailed(entry.id, it) }

    override suspend fun delete(id: String) =
        remote.delete(collection, id) { onWriteFailed(id, it) }

    private fun observeAll(): Flow<List<T>> =
        remote.observe(collection).map { documents -> documents.mapNotNull { it.toEntryOrNull() } }

    // A malformed document (bad value or a date outside LocalDate) is skipped alone,
    // so one hand-edited document cannot stop the whole list from loading.
    private fun RemoteEntry<D>.toEntryOrNull(): T? = try {
        toDomain(dto, id)
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: DateTimeException) {
        null
    }
}

private fun logEntryWriteFailure(id: String, error: Throwable) {
    Log.w("FirestoreEntryRepository", "Write of entry $id was rejected", error)
}
