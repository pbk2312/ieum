package com.ieum.member.adapter.output.persistence.auth

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.Instant

interface RefreshTokenJpaRepository : JpaRepository<RefreshTokenJpaEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findByTokenHash(tokenHash: String): RefreshTokenJpaEntity?

    @Modifying
    @Query(
        "UPDATE RefreshTokenJpaEntity t SET t.revokedAt = :now WHERE t.familyId = :familyId AND t.revokedAt IS NULL",
    )
    fun revokeFamily(
        familyId: String,
        now: Instant,
    )

    @Modifying
    @Query(
        "UPDATE RefreshTokenJpaEntity t SET t.revokedAt = :now WHERE t.memberId = :memberId AND t.revokedAt IS NULL",
    )
    fun revokeAllByMemberId(
        memberId: Long,
        now: Instant,
    )
}
