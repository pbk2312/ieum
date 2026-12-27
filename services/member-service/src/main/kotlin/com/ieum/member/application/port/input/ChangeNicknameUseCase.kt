package com.ieum.member.application.port.input

import com.ieum.member.domain.member.Member

interface ChangeNicknameUseCase {
    fun changeNickname(
        memberId: Long,
        nickname: String,
    ): Member
}
