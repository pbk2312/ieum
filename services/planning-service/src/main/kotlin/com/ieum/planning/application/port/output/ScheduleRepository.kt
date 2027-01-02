package com.ieum.planning.application.port.output

import com.ieum.planning.domain.schedule.Schedule
import com.ieum.planning.domain.schedule.ScheduleCandidate
import java.time.Instant

interface ScheduleRepository {
    /** 후보가 없으면 빈 일정을 반환한다. */
    fun find(gatheringId: Long): Schedule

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

    /** 모임의 모든 후보에서 이 회원의 표를 지운다. */
    fun removeVotes(
        gatheringId: Long,
        memberId: Long,
    )

    /** null 이면 확정을 취소한다. */
    fun changeConfirmation(
        candidateId: Long,
        confirmedAt: Instant?,
    )

    fun removeAll(gatheringId: Long)
}
