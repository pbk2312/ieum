package com.ieum.member.application.port.output

import com.ieum.member.domain.auth.RefreshToken
import java.time.Instant

interface RefreshTokenRepository {
    fun save(token: RefreshToken): RefreshToken

    /** 같은 토큰의 동시 요청이 차례로 처리되도록 트랜잭션이 끝날 때까지 잠근다. */
    fun findByTokenHashForUpdate(tokenHash: String): RefreshToken?

    fun revokeFamily(
        familyId: String,
        now: Instant,
    )

    fun revokeAllByMemberId(
        memberId: Long,
        now: Instant,
    )
}
