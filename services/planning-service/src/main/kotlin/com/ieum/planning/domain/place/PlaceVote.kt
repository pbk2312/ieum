package com.ieum.planning.domain.place

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import java.time.Instant

/** 한 약속의 장소 후보 전체. 중복, 개수, 확정은 후보를 모두 알아야 판단할 수 있다. */
class PlaceVote(
    candidates: List<PlaceCandidate>,
) {
    /** 올린 순서다. */
    val candidates: List<PlaceCandidate> = candidates.sortedBy { it.id }

    val confirmed: PlaceCandidate? = candidates.find { it.confirmedAt != null }

    fun propose(
        meetupId: Long,
        place: Place,
        proposerId: Long,
        now: Instant,
    ): PlaceCandidate {
        requireOpen()
        if (candidates.any { it.place.isSamePlace(place) }) {
            throw BusinessException(ErrorCode.CONFLICT, "이미 올라온 장소입니다.")
        }
        if (candidates.size >= MAX_CANDIDATES) {
            throw BusinessException(ErrorCode.CONFLICT, "장소는 ${MAX_CANDIDATES}개까지 올릴 수 있습니다.")
        }
        return PlaceCandidate(
            id = null,
            meetupId = meetupId,
            place = place,
            proposerId = proposerId,
            createdAt = now,
        )
    }

    fun requireCanVote(candidateId: Long) {
        candidate(candidateId)
        requireOpen()
    }

    fun requireCanRemove(
        candidateId: Long,
        memberId: Long,
        isOwner: Boolean,
    ) {
        if (candidate(candidateId).proposerId != memberId && !isOwner) {
            throw BusinessException(ErrorCode.FORBIDDEN, "장소를 올린 사람과 모임장만 삭제할 수 있습니다.")
        }
        requireOpen()
    }

    /** 이미 확정한 후보를 다시 확정하는 것은 허용한다. */
    fun requireCanConfirm(candidateId: Long) {
        candidate(candidateId)
        if (confirmed?.id != candidateId) requireOpen()
    }

    private fun candidate(id: Long): PlaceCandidate =
        candidates.find { it.id == id } ?: throw BusinessException(ErrorCode.NOT_FOUND, "장소를 찾을 수 없습니다.")

    /** 확정한 장소가 있으면 예외를 던진다. */
    fun requireOpen() {
        if (confirmed != null) {
            throw BusinessException(ErrorCode.CONFLICT, "장소가 확정됐습니다. 바꾸려면 모임장이 확정을 취소해야 합니다.")
        }
    }

    companion object {
        const val MAX_CANDIDATES = 20
    }
}
