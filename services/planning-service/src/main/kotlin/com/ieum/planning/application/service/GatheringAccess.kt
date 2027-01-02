package com.ieum.planning.application.service

import com.ieum.planning.application.port.output.GatheringParticipantRepository
import com.ieum.planning.application.port.output.GatheringRepository
import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import com.ieum.planning.domain.gathering.Gathering
import org.springframework.stereotype.Component

/**
 * 모임에 속한 데이터를 바꾸기 전에 모임을 잠그고 권한을 확인한다.
 * 잠그는 메서드는 READ_COMMITTED 트랜잭션 안에서 불러야 한다.
 */
@Component
class GatheringAccess(
    private val gatheringRepository: GatheringRepository,
    private val participantRepository: GatheringParticipantRepository,
) {
    fun lockAsOwner(
        gatheringId: Long,
        memberId: Long,
    ): Gathering = lockAsParticipant(gatheringId, memberId).apply { requireOwner(memberId) }

    fun lockAsParticipant(
        gatheringId: Long,
        memberId: Long,
    ): Gathering {
        val gathering = gatheringRepository.findByIdForUpdate(gatheringId) ?: throw gatheringNotFound()
        requireParticipant(gatheringId, memberId)
        return gathering
    }

    fun requireParticipant(
        gatheringId: Long,
        memberId: Long,
    ) {
        if (!participantRepository.exists(gatheringId, memberId)) throw gatheringNotFound()
    }

    // 참여하지 않은 회원이 모임의 존재를 구분할 수 없도록 두 경우의 응답이 같아야 한다
    fun gatheringNotFound() = BusinessException(ErrorCode.NOT_FOUND, "모임을 찾을 수 없습니다.")
}
