package com.ieum.member.adapter.output.persistence.auth

import com.ieum.member.domain.auth.RefreshToken
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "refresh_tokens")
class RefreshTokenJpaEntity(
    @Column(nullable = false, updatable = false)
    val memberId: Long,
    @Column(nullable = false, updatable = false, length = 36)
    val familyId: String,
    @Column(nullable = false, updatable = false, length = 64)
    val tokenHash: String,
    @Column(nullable = false, updatable = false)
    val createdAt: Instant,
    @Column(nullable = false, updatable = false)
    val expiresAt: Instant,
    usedAt: Instant?,
    revokedAt: Instant?,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    @Column
    var usedAt: Instant? = usedAt
        protected set

    @Column
    var revokedAt: Instant? = revokedAt
        protected set

    fun update(token: RefreshToken) {
        usedAt = token.usedAt
        revokedAt = token.revokedAt
    }

    fun toDomain(): RefreshToken =
        RefreshToken(
            id = id,
            memberId = memberId,
            familyId = familyId,
            tokenHash = tokenHash,
            createdAt = createdAt,
            expiresAt = expiresAt,
            usedAt = usedAt,
            revokedAt = revokedAt,
        )

    companion object {
        fun from(token: RefreshToken): RefreshTokenJpaEntity =
            RefreshTokenJpaEntity(
                memberId = token.memberId,
                familyId = token.familyId,
                tokenHash = token.tokenHash,
                createdAt = token.createdAt,
                expiresAt = token.expiresAt,
                usedAt = token.usedAt,
                revokedAt = token.revokedAt,
            )
    }
}
