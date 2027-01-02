package com.ieum.planning.adapter.output.persistence.gathering

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface GatheringParticipantJpaRepository : JpaRepository<GatheringParticipantJpaEntity, Long> {
    fun existsByGatheringIdAndMemberId(
        gatheringId: Long,
        memberId: Long,
    ): Boolean

    fun findAllByGatheringIdOrderById(gatheringId: Long): List<GatheringParticipantJpaEntity>

    fun countByGatheringId(gatheringId: Long): Int

    @Query(
        """
        SELECT p.gatheringId AS gatheringId, COUNT(p) AS participantCount
        FROM GatheringParticipantJpaEntity p
        WHERE p.gatheringId IN :gatheringIds
        GROUP BY p.gatheringId
        """,
    )
    fun countByGatheringIds(gatheringIds: Collection<Long>): List<ParticipantCount>

    @Modifying
    @Query("DELETE FROM GatheringParticipantJpaEntity p WHERE p.gatheringId = :gatheringId AND p.memberId = :memberId")
    fun deleteParticipant(
        gatheringId: Long,
        memberId: Long,
    )

    @Modifying
    @Query("DELETE FROM GatheringParticipantJpaEntity p WHERE p.gatheringId = :gatheringId")
    fun deleteParticipants(gatheringId: Long)

    interface ParticipantCount {
        val gatheringId: Long
        val participantCount: Long
    }
}
