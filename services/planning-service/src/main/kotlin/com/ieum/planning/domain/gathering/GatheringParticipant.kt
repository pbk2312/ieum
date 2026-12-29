package com.ieum.planning.domain.gathering

import java.time.Instant

/** 모임장도 참여자다. 누가 모임장인지는 [Gathering.ownerId] 로만 정한다. */
data class GatheringParticipant(
    val gatheringId: Long,
    val memberId: Long,
    val joinedAt: Instant,
)
