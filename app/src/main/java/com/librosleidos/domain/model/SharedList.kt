package com.librosleidos.domain.model

/**
 * A named list of book or movie copies shared by equal members (design D1; no owner or role). The [kind]
 * never changes (movies-section design D9); lists created before movies are [ListKind.BOOKS].
 */
data class SharedList(val id: String, val name: String, val kind: ListKind = ListKind.BOOKS)

/** A member of a list. The uid is also the member document id; there are no roles. */
data class Member(val uid: String, val displayName: String)
