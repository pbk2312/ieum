package com.ieum.planning.application.port.input

import com.ieum.planning.domain.gathering.Gathering
import com.ieum.planning.domain.gathering.GatheringParticipant

interface GetGatheringUseCase {
    /** 참여한 모임을 최신순으로 반환한다. */
    fun getMine(memberId: Long): List<GatheringSummary>

    fun getDetail(
        gatheringId: Long,
        memberId: Long,
    ): GatheringDetail
}

data class GatheringSummary(
    val gathering: Gathering,
    val participantCount: Int,
)

data class GatheringDetail(
    val gathering: Gathering,
    val participants: List<GatheringParticipant>,
)
