package com.ieum.planning.domain.schedule

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** 한 약속의 후보 일정 전체. 중복, 개수, 확정은 후보를 모두 알아야 판단할 수 있다. */
class Schedule(
    candidates: List<ScheduleCandidate>,
) {
    /** 날짜순이다. 같은 날이면 시간을 정하지 않은 후보가 먼저다. */
    val candidates: List<ScheduleCandidate> =
        candidates.sortedWith(
            compareBy<ScheduleCandidate> { it.slot.date }
                .thenBy(nullsFirst<LocalTime>()) { it.slot.startTime }
                .thenBy { it.id },
        )

    val confirmed: ScheduleCandidate? = candidates.find { it.confirmedAt != null }

    fun propose(
        meetupId: Long,
        slot: ScheduleSlot,
        proposerId: Long,
        today: LocalDate,
        now: Instant,
    ): ScheduleCandidate {
        slot.requireCanPropose(today)
        requireOpen()
        if (candidates.any { it.slot == slot }) {
            throw BusinessException(ErrorCode.CONFLICT, "이미 올라온 일정입니다.")
        }
        if (candidates.size >= MAX_CANDIDATES) {
            throw BusinessException(ErrorCode.CONFLICT, "후보 일정은 ${MAX_CANDIDATES}개까지 올릴 수 있습니다.")
        }
        return ScheduleCandidate(
            id = null,
            meetupId = meetupId,
            slot = slot,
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
            throw BusinessException(ErrorCode.FORBIDDEN, "후보를 올린 사람과 모임장만 삭제할 수 있습니다.")
        }
        requireOpen()
    }

    /** 이미 확정한 후보를 다시 확정하는 것은 날짜가 지났어도 허용한다. */
    fun requireCanConfirm(
        candidateId: Long,
        today: LocalDate,
    ) {
        val candidate = candidate(candidateId)
        if (confirmed?.id == candidateId) return
        requireOpen()
        if (candidate.slot.date < today) {
            throw BusinessException(ErrorCode.CONFLICT, "지난 날짜의 일정은 확정할 수 없습니다.")
        }
    }

    private fun candidate(id: Long): ScheduleCandidate =
        candidates.find { it.id == id } ?: throw BusinessException(ErrorCode.NOT_FOUND, "후보 일정을 찾을 수 없습니다.")

    /** 확정한 일정이 있으면 예외를 던진다. */
    fun requireOpen() {
        if (confirmed != null) {
            throw BusinessException(ErrorCode.CONFLICT, "일정이 확정됐습니다. 바꾸려면 모임장이 확정을 취소해야 합니다.")
        }
    }

    companion object {
        const val MAX_CANDIDATES = 20
    }
}
