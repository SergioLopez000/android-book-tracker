package com.librosleidos.domain.model

import java.time.Duration
import java.time.Instant

/**
 * An in-app invite code for a list (design D13, D14, P1). It records no creator.
 * Build one with [issue], which applies the defaults (7 days, 10 uses) and the
 * maximums (7 days, 50 uses) that the security rules also enforce.
 */
data class Invite(
    val code: String,
    val listId: String,
    val expiresAt: Instant,
    val maxUses: Int,
    val uses: Int = 0
) {
    companion object {
        const val DEFAULT_MAX_USES = 10
        const val MAX_USES = 50
        val MAX_VALIDITY: Duration = Duration.ofDays(7)

        /**
         * The rules bound `expiresAt` by the server time plus 7 days, and the device clock may run ahead of the
         * server, so an invite is issued this much inside that cap.
         */
        val CLOCK_SKEW_MARGIN: Duration = Duration.ofMinutes(1)

        fun issue(
            code: String,
            listId: String,
            now: Instant,
            maxUses: Int = DEFAULT_MAX_USES,
            validity: Duration = MAX_VALIDITY
        ): Invite = Invite(
            code = code,
            listId = listId,
            expiresAt = now.plus(minOf(validity, MAX_VALIDITY - CLOCK_SKEW_MARGIN)),
            maxUses = maxUses.coerceIn(1, MAX_USES)
        )
    }
}
