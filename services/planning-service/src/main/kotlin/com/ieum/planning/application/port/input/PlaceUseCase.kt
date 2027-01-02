package com.ieum.planning.application.port.input

import com.ieum.planning.domain.place.Place
import com.ieum.planning.domain.place.PlaceVote

/** 참여자만 쓸 수 있다. 바꾸는 메서드는 바뀐 뒤의 장소 투표 전체를 반환한다. */
interface PlaceUseCase {
    fun get(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
    ): PlaceVote

    fun propose(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        place: Place,
    ): PlaceVote

    /** 장소를 올린 사람과 모임장만 할 수 있다. */
    fun removeCandidate(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): PlaceVote

    fun vote(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): PlaceVote

    fun cancelVote(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): PlaceVote

    /** 모임장만 할 수 있다. 확정하면 취소할 때까지 후보와 투표를 바꿀 수 없다. */
    fun confirm(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): PlaceVote

    /** 모임장만 할 수 있다. 확정한 장소가 없으면 바꾸지 않는다. */
    fun cancelConfirmation(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
    ): PlaceVote
}
