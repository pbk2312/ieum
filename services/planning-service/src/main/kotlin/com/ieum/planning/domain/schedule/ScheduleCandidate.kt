package com.ieum.planning.domain.schedule

import java.time.Instant

data class ScheduleCandidate(
    val id: Long?,
    val gatheringId: Long,
    val slot: ScheduleSlot,
    val proposerId: Long,
    val createdAt: Instant,
    val confirmedAt: Instant? = null,
    /** 투표한 순서다. */
    val voterIds: List<Long> = emptyList(),
)
