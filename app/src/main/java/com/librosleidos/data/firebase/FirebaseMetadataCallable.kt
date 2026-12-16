package com.librosleidos.data.firebase

import com.google.firebase.FirebaseApp
import com.google.firebase.functions.FirebaseFunctions
import com.librosleidos.data.remote.MetadataCallable
import kotlinx.coroutines.tasks.await

/**
 * Real [MetadataCallable] over [FirebaseFunctions] in `europe-southwest1` (design D5, D7).
 * Pure SDK glue, exempted from JVM unit tests like the other `Firebase*Remote` adapters.
 */
class FirebaseMetadataCallable(
    private val functions: () -> FirebaseFunctions = {
        FirebaseFunctions.getInstance(FirebaseApp.getInstance(), REGION)
    }
) : MetadataCallable {

    override suspend fun call(query: String): Any? = functions()
        .getHttpsCallable(CALLABLE_NAME)
        .call(mapOf("query" to query))
        .await()
        .data

    companion object {
        const val REGION = "europe-southwest1"
        const val CALLABLE_NAME = "searchBookMetadata"
    }
}
