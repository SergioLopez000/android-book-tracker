package com.librosleidos.domain.port

import java.security.SecureRandom
import java.util.Random

/** Produces invite codes (design P1). Behind a port so tests can inject a deterministic source. */
interface InviteCodeGenerator {
    fun newCode(): String
}

/** 12 characters of Crockford base32 (no I, L, O, U), drawn from [random], a [SecureRandom] by default. */
class CrockfordInviteCodeGenerator(private val random: Random = SecureRandom()) :
    InviteCodeGenerator {
    override fun newCode(): String = buildString(CODE_LENGTH) {
        repeat(CODE_LENGTH) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
    }

    private companion object {
        const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
        const val CODE_LENGTH = 12
    }
}
