package com.ieum.planning.adapter.output.persistence.gathering

import com.ieum.planning.application.port.output.GatheringParticipantRepository
import com.ieum.planning.domain.gathering.GatheringParticipant
import org.springframework.stereotype.Repository

@Repository
class GatheringParticipantPersistenceAdapter(
    private val jpaRepository: GatheringParticipantJpaRepository,
) : GatheringParticipantRepository {
    override fun add(participant: GatheringParticipant) {
        jpaRepository.saveAndFlush(GatheringParticipantJpaEntity.from(participant))
    }

    override fun exists(
        gatheringId: Long,
        memberId: Long,
    ): Boolean = jpaRepository.existsByGatheringIdAndMemberId(gatheringId, memberId)

    override fun findAll(gatheringId: Long): List<GatheringParticipant> =
        jpaRepository.findAllByGatheringIdOrderById(gatheringId).map { it.toDomain() }

    override fun count(gatheringId: Long): Int = jpaRepository.countByGatheringId(gatheringId)

    override fun countByGatheringIds(gatheringIds: Collection<Long>): Map<Long, Int> =
        if (gatheringIds.isEmpty()) {
            emptyMap()
        } else {
            jpaRepository.countByGatheringIds(gatheringIds).associate { it.gatheringId to it.participantCount.toInt() }
        }

    override fun remove(
        gatheringId: Long,
        memberId: Long,
    ) = jpaRepository.deleteParticipant(gatheringId, memberId)

    override fun removeAll(gatheringId: Long) = jpaRepository.deleteParticipants(gatheringId)
}
