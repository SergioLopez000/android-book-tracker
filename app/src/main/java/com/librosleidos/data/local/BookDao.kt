package com.librosleidos.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO for [BookEntity] (design: Interfaces / Contracts). Rows are keyed
 * by a client-generated String id. Filtering and sorting happen in the pure
 * `filterAndSort` (design D3), so the DAO exposes one unfiltered stream.
 */
@Dao
interface BookDao {

    @Query("SELECT * FROM books")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun findById(id: String): BookEntity?

    @Upsert
    suspend fun upsert(entity: BookEntity)

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun deleteById(id: String)
}
