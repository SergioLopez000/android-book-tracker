package com.librosleidos.data.firebase

import com.google.firebase.Timestamp
import com.librosleidos.domain.model.Invite

/** The `invites/{code}` document: `{listId, expiresAt, maxUses, uses}` and no creator (design D14). */
object InviteMapper {
    /** A new invite always starts at `uses == 0`, whatever [invite] carries (the rules require it). */
    fun toFields(invite: Invite): Map<String, Any> = mapOf(
        "listId" to invite.listId,
        "expiresAt" to Timestamp(invite.expiresAt.epochSecond, invite.expiresAt.nano),
        "maxUses" to invite.maxUses,
        "uses" to 0
    )

    fun fromFields(code: String, fields: Map<String, Any?>): Invite? = runCatching {
        Invite(
            code = code,
            listId = fields["listId"] as String,
            expiresAt = (fields["expiresAt"] as Timestamp).toInstant(),
            maxUses = (fields["maxUses"] as Number).toInt(),
            uses = (fields["uses"] as Number).toInt()
        )
    }.getOrNull()
}
