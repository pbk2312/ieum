package com.ieum.planning.application.port.output

import com.ieum.planning.domain.gathering.GatheringParticipant

interface GatheringParticipantRepository {
    fun add(participant: GatheringParticipant)

    fun exists(
        gatheringId: Long,
        memberId: Long,
    ): Boolean

    /** 참여한 순서로 반환한다. */
    fun findAll(gatheringId: Long): List<GatheringParticipant>

    fun count(gatheringId: Long): Int

    fun countByGatheringIds(gatheringIds: Collection<Long>): Map<Long, Int>

    fun remove(
        gatheringId: Long,
        memberId: Long,
    )

    fun removeAll(gatheringId: Long)
}
