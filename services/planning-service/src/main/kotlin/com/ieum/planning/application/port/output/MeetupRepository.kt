package com.ieum.planning.application.port.output

import com.ieum.planning.domain.meetup.Meetup

interface MeetupRepository {
    /** 새 약속이면 ID 가 채워진 약속을 반환한다. */
    fun save(meetup: Meetup): Meetup

    /** 다른 모임의 약속이면 null 이다. */
    fun find(
        gatheringId: Long,
        meetupId: Long,
    ): Meetup?

    /** 최신순으로 반환한다. */
    fun findAll(gatheringId: Long): List<Meetup>

    fun count(gatheringId: Long): Int

    /** 후보를 먼저 지워야 한다. */
    fun delete(meetupId: Long)

    /** 후보를 먼저 지워야 한다. */
    fun removeAll(gatheringId: Long)
}
