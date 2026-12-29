package com.ieum.planning.application.port.input

import com.ieum.planning.domain.gathering.Gathering
import com.ieum.planning.domain.gathering.InviteCode

interface JoinGatheringUseCase {
    fun preview(
        inviteCode: InviteCode,
        memberId: Long,
    ): GatheringInvitePreview

    /** 이미 참여한 회원이면 바꾸지 않고 현재 상태를 반환한다. */
    fun join(
        inviteCode: InviteCode,
        memberId: Long,
    ): GatheringDetail

    fun leave(
        gatheringId: Long,
        memberId: Long,
    )
}

data class GatheringInvitePreview(
    val gathering: Gathering,
    val participantCount: Int,
    val joined: Boolean,
)
