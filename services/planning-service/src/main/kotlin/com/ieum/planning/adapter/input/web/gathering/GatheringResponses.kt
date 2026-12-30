package com.ieum.planning.adapter.input.web.gathering

import com.ieum.planning.application.port.input.GatheringDetail
import com.ieum.planning.application.port.input.GatheringInvitePreview
import com.ieum.planning.application.port.input.GatheringSummary
import com.ieum.planning.domain.gathering.Gathering
import com.ieum.planning.domain.gathering.InviteCode
import java.time.Instant

data class GatheringSummaryResponse(
    val id: Long,
    val name: String,
    val description: String?,
    val ownerId: Long,
    val participantCount: Int,
    val createdAt: Instant,
) {
    companion object {
        fun from(summary: GatheringSummary): GatheringSummaryResponse =
            GatheringSummaryResponse(
                id = summary.gathering.requiredId(),
                name = summary.gathering.name,
                description = summary.gathering.description,
                ownerId = summary.gathering.ownerId,
                participantCount = summary.participantCount,
                createdAt = summary.gathering.createdAt,
            )
    }
}

data class GatheringDetailResponse(
    val id: Long,
    val name: String,
    val description: String?,
    val ownerId: Long,
    val inviteCode: String,
    val maxParticipants: Int,
    val participants: List<ParticipantResponse>,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(detail: GatheringDetail): GatheringDetailResponse =
            GatheringDetailResponse(
                id = detail.gathering.requiredId(),
                name = detail.gathering.name,
                description = detail.gathering.description,
                ownerId = detail.gathering.ownerId,
                inviteCode = detail.gathering.inviteCode.value,
                maxParticipants = Gathering.MAX_PARTICIPANTS,
                participants =
                    detail.participants.map {
                        ParticipantResponse(it.memberId, detail.gathering.isOwner(it.memberId), it.joinedAt)
                    },
                createdAt = detail.gathering.createdAt,
                updatedAt = detail.gathering.updatedAt,
            )
    }
}

data class ParticipantResponse(
    val memberId: Long,
    val owner: Boolean,
    val joinedAt: Instant,
)

data class InviteCodeResponse(
    val inviteCode: String,
) {
    companion object {
        fun from(inviteCode: InviteCode): InviteCodeResponse = InviteCodeResponse(inviteCode.value)
    }
}

/** 아직 참여하지 않은 회원도 보므로 참여자를 넣지 않고, 모임 ID 는 참여자에게만 준다. */
data class GatheringInviteResponse(
    val name: String,
    val participantCount: Int,
    val maxParticipants: Int,
    val joined: Boolean,
    val gatheringId: Long?,
) {
    companion object {
        fun from(preview: GatheringInvitePreview): GatheringInviteResponse =
            GatheringInviteResponse(
                name = preview.gathering.name,
                participantCount = preview.participantCount,
                maxParticipants = Gathering.MAX_PARTICIPANTS,
                joined = preview.joined,
                gatheringId = if (preview.joined) preview.gathering.requiredId() else null,
            )
    }
}

private fun Gathering.requiredId(): Long = requireNotNull(id) { "저장하지 않은 모임은 응답할 수 없습니다." }
