package com.ieum.member.application.port.output

import com.ieum.member.domain.member.Member

interface MemberRepository {
    /** 새 회원이면 ID 가 채워진 회원을 반환한다. */
    fun save(member: Member): Member

    fun findById(id: Long): Member?
}
