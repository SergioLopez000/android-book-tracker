package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Invite
import com.librosleidos.domain.port.InviteCodeGenerator
import com.librosleidos.domain.port.InviteRepository
import java.time.Duration
import java.time.Instant

/** Spec shared-book-lists "Invite Codes": 7 days and 10 uses by default, never more; a taken code is redrawn. */
class CreateInviteUseCase(
    private val repository: InviteRepository,
    private val generator: InviteCodeGenerator,
    private val now: () -> Instant = Instant::now
) {
    suspend operator fun invoke(
        listId: String,
        maxUses: Int = Invite.DEFAULT_MAX_USES,
        validity: Duration = Invite.MAX_VALIDITY
    ): Invite {
        repeat(MAX_ATTEMPTS) {
            val code = generator.newCode()
            if (!repository.codeExists(code)) {
                return Invite.issue(code, listId, now(), maxUses, validity).also {
                    repository.create(it)
                }
            }
        }
        error("No free invite code after $MAX_ATTEMPTS attempts")
    }

    private companion object {
        const val MAX_ATTEMPTS = 5
    }
}
