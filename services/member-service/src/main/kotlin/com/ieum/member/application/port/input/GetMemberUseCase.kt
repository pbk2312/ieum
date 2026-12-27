package com.ieum.member.application.port.input

import com.ieum.member.domain.member.Member
import com.ieum.member.domain.member.OAuthIdentity

interface GetMemberUseCase {
    /** 탈퇴한 회원도 비식별화된 상태로 반환한다. */
    fun getById(memberId: Long): Member

    fun getByOAuthIdentity(identity: OAuthIdentity): Member
}
