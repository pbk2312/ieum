package com.ieum.member.adapter.input.web.member

import com.ieum.member.domain.member.Member
import com.ieum.member.domain.member.MemberStatus

/** 인증 없이 공개된다. 탈퇴 회원의 수정 시각은 탈퇴 시각이므로 시각을 넣지 않는다. */
data class MemberResponse(
    val id: Long,
    val nickname: String,
    val profileImage: String?,
    val status: MemberStatus,
) {
    companion object {
        fun from(member: Member): MemberResponse =
            MemberResponse(
                id = requireNotNull(member.id) { "저장하지 않은 회원은 응답할 수 없습니다." },
                nickname = member.nickname,
                profileImage = member.profileImage,
                status = member.status,
            )
    }
}
