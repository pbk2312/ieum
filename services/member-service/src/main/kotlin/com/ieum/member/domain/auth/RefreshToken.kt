package com.ieum.member.domain.auth

import java.time.Duration
import java.time.Instant

/** 원문은 갖지 않는다. 한 번의 로그인에서 이어진 토큰은 [familyId] 가 같다. */
class RefreshToken(
    val id: Long?,
    val memberId: Long,
    val familyId: String,
    val tokenHash: String,
    val createdAt: Instant,
    val expiresAt: Instant,
    usedAt: Instant? = null,
    val revokedAt: Instant? = null,
) {
    var usedAt: Instant? = usedAt
        private set

    val isUsed: Boolean get() = usedAt != null

    fun isActive(now: Instant): Boolean = !isUsed && revokedAt == null && now < expiresAt

    fun use(now: Instant) {
        if (!isActive(now)) throw InvalidRefreshTokenException()
        usedAt = now
    }

    companion object {
        val VALIDITY: Duration = Duration.ofDays(14)

        fun issue(
            memberId: Long,
            familyId: String,
            tokenHash: String,
            now: Instant,
        ): RefreshToken =
            RefreshToken(
                id = null,
                memberId = memberId,
                familyId = familyId,
                tokenHash = tokenHash,
                createdAt = now,
                expiresAt = now.plus(VALIDITY),
            )
    }
}
