package com.librosleidos.domain.model

/** A named list of book copies shared by equal members (design D1; no owner or role). */
data class SharedList(val id: String, val name: String)

/** A member of a list. The uid is also the member document id; there are no roles. */
data class Member(val uid: String, val displayName: String)
