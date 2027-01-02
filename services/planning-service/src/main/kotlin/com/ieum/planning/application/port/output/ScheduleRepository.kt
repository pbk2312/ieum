package com.ieum.planning.application.port.output

import com.ieum.planning.domain.schedule.Schedule
import com.ieum.planning.domain.schedule.ScheduleCandidate
import com.ieum.planning.domain.schedule.ScheduleSlot
import java.time.Instant

interface ScheduleRepository {
    /** 후보가 없으면 빈 일정을 반환한다. */
    fun find(meetupId: Long): Schedule

    /** 후보가 없는 약속은 결과에 없다. */
    fun countCandidates(meetupIds: Collection<Long>): Map<Long, Int>

    /** 일정을 확정하지 않은 약속은 결과에 없다. */
    fun findConfirmedSlots(meetupIds: Collection<Long>): Map<Long, ScheduleSlot>

    /** ID 가 채워진 후보를 반환한다. */
    fun addCandidate(candidate: ScheduleCandidate): ScheduleCandidate

    /** 후보에 있는 표도 함께 지운다. */
    fun removeCandidate(candidateId: Long)

    /** 이미 투표했으면 바꾸지 않는다. */
    fun addVote(
        candidateId: Long,
        memberId: Long,
        now: Instant,
    )

    fun removeVote(
        candidateId: Long,
        memberId: Long,
    )

    /** 모임의 모든 약속에서 이 회원의 표를 지운다. */
    fun removeVotes(
        gatheringId: Long,
        memberId: Long,
    )

    /** null 이면 확정을 취소한다. */
    fun changeConfirmation(
        candidateId: Long,
        confirmedAt: Instant?,
    )

    /** 약속의 후보와 표를 모두 지운다. */
    fun removeByMeetup(meetupId: Long)

    /** 모임의 모든 약속에서 후보와 표를 지운다. */
    fun removeAll(gatheringId: Long)
}
