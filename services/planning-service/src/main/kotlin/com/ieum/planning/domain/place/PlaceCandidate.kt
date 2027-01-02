package com.ieum.planning.domain.place

import java.time.Instant

data class PlaceCandidate(
    val id: Long?,
    val meetupId: Long,
    val place: Place,
    val proposerId: Long,
    val createdAt: Instant,
    val confirmedAt: Instant? = null,
    /** 투표한 순서다. */
    val voterIds: List<Long> = emptyList(),
)
