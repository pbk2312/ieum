package com.ieum.planning.application.port.output

import com.ieum.planning.domain.place.PlaceCandidate
import com.ieum.planning.domain.place.PlaceVote
import java.time.Instant

interface PlaceRepository {
    /** 후보가 없으면 빈 투표를 반환한다. */
    fun find(meetupId: Long): PlaceVote

    /** 장소를 확정하지 않은 약속은 결과에 없다. */
    fun findConfirmedNames(meetupIds: Collection<Long>): Map<Long, String>

    /** ID 가 채워진 후보를 반환한다. */
    fun addCandidate(candidate: PlaceCandidate): PlaceCandidate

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
