package com.ieum.planning.domain.gathering

import java.security.SecureRandom
import java.util.Base64

/** 아는 사람은 누구나 참여할 수 있으므로 추측할 수 없는 길이여야 한다. */
data class InviteCode(
    val value: String,
) {
    companion object {
        private const val RANDOM_BYTES = 16
        private val random = SecureRandom()

        fun generate(): InviteCode {
            val bytes = ByteArray(RANDOM_BYTES).also(random::nextBytes)
            return InviteCode(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes))
        }
    }
}
