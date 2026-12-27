package com.ieum.member.application.port.input

import com.ieum.member.domain.member.Member
import com.ieum.member.domain.member.OAuthIdentity

interface RegisterMemberUseCase {
    fun register(command: RegisterMemberCommand): Member
}

data class RegisterMemberCommand(
    val nickname: String,
    val profileImage: String?,
    val identity: OAuthIdentity,
)
