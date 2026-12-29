package com.ieum.planning.adapter.output.persistence.gathering

import com.ieum.planning.application.port.output.GatheringRepository
import com.ieum.planning.domain.gathering.Gathering
import com.ieum.planning.domain.gathering.InviteCode
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class GatheringPersistenceAdapter(
    private val jpaRepository: GatheringJpaRepository,
) : GatheringRepository {
    override fun save(gathering: Gathering): Gathering {
        val entity = gathering.id?.let { updatedEntity(it, gathering) } ?: GatheringJpaEntity.from(gathering)
        return jpaRepository.saveAndFlush(entity).toDomain()
    }

    override fun findById(id: Long): Gathering? = jpaRepository.findByIdOrNull(id)?.toDomain()

    override fun findByIdForUpdate(id: Long): Gathering? = jpaRepository.findByIdForUpdate(id)?.toDomain()

    override fun findIdByInviteCode(inviteCode: InviteCode): Long? = jpaRepository.findIdByInviteCode(inviteCode.value)

    override fun findAllByMemberId(memberId: Long): List<Gathering> =
        jpaRepository.findAllByMemberId(memberId).map { it.toDomain() }

    override fun delete(id: Long) = jpaRepository.deleteById(id)

    private fun updatedEntity(
        id: Long,
        gathering: Gathering,
    ): GatheringJpaEntity {
        val entity = checkNotNull(jpaRepository.findByIdOrNull(id)) { "저장된 적 없는 모임 ID 입니다: $id" }
        entity.update(gathering)
        return entity
    }
}
