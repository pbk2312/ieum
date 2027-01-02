package com.ieum.planning.application.port.input

import com.ieum.planning.domain.meetup.Meetup
import com.ieum.planning.domain.schedule.ScheduleSlot

/** 참여자만 쓸 수 있다. 바꾸고 지우는 것은 약속을 만든 사람과 모임장만 할 수 있다. */
interface MeetupUseCase {
    /** 최신순으로 반환한다. */
    fun getAll(
        gatheringId: Long,
        memberId: Long,
    ): List<MeetupSummary>

    fun create(
        gatheringId: Long,
        memberId: Long,
        name: String,
    ): MeetupSummary

    fun rename(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        name: String,
    ): MeetupSummary

    /** 후보와 표도 함께 지운다. 일정이나 장소가 확정된 약속은 확정을 취소해야 지울 수 있다. */
    fun delete(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
    )
}

data class MeetupSummary(
    val meetup: Meetup,
    val confirmedSlot: ScheduleSlot?,
    /** 일정 후보의 수다. */
    val candidateCount: Int,
    val confirmedPlaceName: String?,
)
