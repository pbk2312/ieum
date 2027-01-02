package com.ieum.planning.domain.meetup

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import com.ieum.planning.domain.text.DisplayText
import java.time.Instant

/** 모임이 한 번 만나는 약속. 일정은 약속마다 따로 정한다. */
class Meetup private constructor(
    val id: Long?,
    val gatheringId: Long,
    name: String,
    val creatorId: Long,
    val createdAt: Instant,
) {
    var name: String = name
        private set

    fun rename(name: String) {
        this.name = normalizeName(name)
    }

    fun requireCanManage(
        memberId: Long,
        isOwner: Boolean,
    ) {
        if (creatorId != memberId && !isOwner) {
            throw BusinessException(ErrorCode.FORBIDDEN, "약속을 만든 사람과 모임장만 할 수 있습니다.")
        }
    }

    companion object {
        const val MAX_PER_GATHERING = 100

        /** [meetupCount] 는 모임에 이미 있는 약속의 수다. */
        fun create(
            gatheringId: Long,
            name: String,
            creatorId: Long,
            meetupCount: Int,
            now: Instant,
        ): Meetup {
            val normalized = normalizeName(name)
            if (meetupCount >= MAX_PER_GATHERING) {
                throw BusinessException(ErrorCode.CONFLICT, "약속은 모임마다 ${MAX_PER_GATHERING}개까지 만들 수 있습니다.")
            }
            return Meetup(null, gatheringId, normalized, creatorId, now)
        }

        /** 저장된 값을 복원한다. 규칙이 바뀌어도 기존 약속을 읽을 수 있도록 검증하지 않는다. */
        fun restore(
            id: Long,
            gatheringId: Long,
            name: String,
            creatorId: Long,
            createdAt: Instant,
        ): Meetup = Meetup(id, gatheringId, name, creatorId, createdAt)

        private fun normalizeName(name: String): String = DisplayText.normalizeName("약속", name)
    }
}
