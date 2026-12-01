package com.librosleidos.domain.usecase

import com.librosleidos.domain.model.Member
import com.librosleidos.domain.port.InviteRepository
import com.librosleidos.domain.port.JoinResult
import java.time.Instant

/**
 * Spec shared-book-lists "Invite Codes": the entered code is normalized like Crockford base32 (case,
 * separators, `I`/`L` as 1, `O` as 0) and must be 12 characters before the server is asked (design D13).
 */
class JoinListUseCase(
    private val repository: InviteRepository,
    private val now: () -> Instant = Instant::now
) {
    suspend operator fun invoke(rawCode: String, member: Member): JoinResult {
        val code = normalize(rawCode) ?: return JoinResult.MalformedCode
        return repository.join(code, member, now())
    }

    private fun normalize(raw: String): String? {
        val code = raw.uppercase().filterNot { it == '-' || it.isWhitespace() }
            .replace('I', '1').replace('L', '1').replace('O', '0')
        return code.takeIf { it.length == CODE_LENGTH && it.all { c -> c in ALPHABET } }
    }

    private companion object {
        const val CODE_LENGTH = 12
        const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    }
}
