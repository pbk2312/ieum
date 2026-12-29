package com.ieum.planning.application.port.input

import com.ieum.planning.domain.gathering.InviteCode

/** 모임장만 할 수 있다. */
interface ManageGatheringUseCase {
    /** null 인 값은 그대로 둔다. */
    fun changeDetails(
        gatheringId: Long,
        memberId: Long,
        name: String?,
        description: String?,
    ): GatheringDetail

    fun delete(
        gatheringId: Long,
        memberId: Long,
    )

    /** 이전 코드는 바로 쓸 수 없게 된다. */
    fun reissueInviteCode(
        gatheringId: Long,
        memberId: Long,
    ): InviteCode

    /** 내보낸 회원이 다시 들어오지 못하도록 초대 코드도 재발급한다. */
    fun removeParticipant(
        gatheringId: Long,
        memberId: Long,
        targetMemberId: Long,
    )
}
