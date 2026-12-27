package com.ieum.member.adapter.input.web.member

import com.ieum.member.domain.member.Member
import com.ieum.member.domain.member.MemberStatus
import java.time.Instant

data class MyMemberResponse(
    val id: Long,
    val nickname: String,
    val profileImage: String?,
    val status: MemberStatus,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(member: Member): MyMemberResponse =
            MyMemberResponse(
                id = requireNotNull(member.id) { "저장하지 않은 회원은 응답할 수 없습니다." },
                nickname = member.nickname,
                profileImage = member.profileImage,
                status = member.status,
                createdAt = member.createdAt,
                updatedAt = member.updatedAt,
            )
    }
}
