package com.librosleidos.data.firebase

import com.google.firebase.firestore.FirebaseFirestore

/**
 * The real [BooksRemote]: [FirestoreEntriesRemote] with [BookCodec]
 * (movies-section design D5), over [FirebaseFirestore] with offline
 * persistence on (spec cloud-book-sync "Offline Read").
 */
@Suppress("FunctionName", "FunctionNaming")
fun FirestoreBooksRemote(store: PersistentFirestore = PersistentFirestore()): BooksRemote =
    FirestoreEntriesRemote(store, BookCodec, tag = "FirestoreBooksRemote")

/** [FirestoreBooksRemote] over a [FirebaseFirestore] factory (emulator ITs). */
@Suppress("FunctionName", "FunctionNaming")
fun FirestoreBooksRemote(firestore: () -> FirebaseFirestore): BooksRemote =
    FirestoreBooksRemote(PersistentFirestore(firestore))
