package com.ieum.planning.application.port.input

import com.ieum.planning.domain.schedule.Schedule
import com.ieum.planning.domain.schedule.ScheduleSlot

/** 참여자만 쓸 수 있다. 바꾸는 메서드는 바뀐 뒤의 약속 일정 전체를 반환한다. */
interface ScheduleUseCase {
    fun get(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
    ): Schedule

    fun propose(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        slot: ScheduleSlot,
    ): Schedule

    /** 후보를 올린 사람과 모임장만 할 수 있다. */
    fun removeCandidate(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): Schedule

    fun vote(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): Schedule

    fun cancelVote(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): Schedule

    /** 모임장만 할 수 있다. 지난 날짜는 확정할 수 없다. 확정하면 취소할 때까지 후보와 투표를 바꿀 수 없다. */
    fun confirm(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): Schedule

    /** 모임장만 할 수 있다. 확정한 일정이 없으면 바꾸지 않는다. */
    fun cancelConfirmation(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
    ): Schedule
}
