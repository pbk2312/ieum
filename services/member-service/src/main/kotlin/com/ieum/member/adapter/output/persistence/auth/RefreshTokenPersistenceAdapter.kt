package com.ieum.member.adapter.output.persistence.auth

import com.ieum.member.application.port.output.RefreshTokenRepository
import com.ieum.member.domain.auth.RefreshToken
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository
import java.time.Instant

@Repository
class RefreshTokenPersistenceAdapter(
    private val jpaRepository: RefreshTokenJpaRepository,
) : RefreshTokenRepository {
    override fun save(token: RefreshToken): RefreshToken {
        val entity = token.id?.let { updatedEntity(it, token) } ?: RefreshTokenJpaEntity.from(token)
        return jpaRepository.save(entity).toDomain()
    }

    override fun findByTokenHashForUpdate(tokenHash: String): RefreshToken? =
        jpaRepository.findByTokenHash(tokenHash)?.toDomain()

    override fun revokeFamily(
        familyId: String,
        now: Instant,
    ) = jpaRepository.revokeFamily(familyId, now)

    override fun revokeAllByMemberId(
        memberId: Long,
        now: Instant,
    ) = jpaRepository.revokeAllByMemberId(memberId, now)

    private fun updatedEntity(
        id: Long,
        token: RefreshToken,
    ): RefreshTokenJpaEntity {
        val entity = checkNotNull(jpaRepository.findByIdOrNull(id)) { "저장된 적 없는 Refresh Token ID 입니다: $id" }
        entity.update(token)
        return entity
    }
}
