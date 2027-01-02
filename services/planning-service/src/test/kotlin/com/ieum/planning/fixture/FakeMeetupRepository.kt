package com.ieum.planning.fixture

import com.ieum.planning.application.port.output.MeetupRepository
import com.ieum.planning.domain.meetup.Meetup

/** 저장하지 않은 변경이 조회 결과에 섞이지 않도록 항상 복사본을 주고받는다. */
class FakeMeetupRepository : MeetupRepository {
    private val meetups = linkedMapOf<Long, Meetup>()
    private var lastId = 0L

    override fun save(meetup: Meetup): Meetup {
        val id = meetup.id ?: (++lastId * ID_STEP)
        meetups[id] = meetup.copyWith(id)
        return meetup.copyWith(id)
    }

    override fun find(
        gatheringId: Long,
        meetupId: Long,
    ): Meetup? = meetups[meetupId]?.takeIf { it.gatheringId == gatheringId }?.copyWith(meetupId)

    override fun findAll(gatheringId: Long): List<Meetup> =
        meetups
            .filterValues { it.gatheringId == gatheringId }
            .map { (id, meetup) -> meetup.copyWith(id) }
            .reversed()

    override fun count(gatheringId: Long): Int = findAll(gatheringId).size

    override fun delete(meetupId: Long) {
        meetups.remove(meetupId)
    }

    override fun removeAll(gatheringId: Long) {
        meetups.values.removeIf { it.gatheringId == gatheringId }
    }

    private fun Meetup.copyWith(id: Long): Meetup = Meetup.restore(id, gatheringId, name, creatorId, createdAt)

    private companion object {
        /** 모임이나 회원의 ID 와 뒤바뀌면 테스트가 실패하도록 겹치지 않는 ID 를 쓴다. */
        const val ID_STEP = 1000L
    }
}
