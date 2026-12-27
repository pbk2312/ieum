package com.ieum.member.adapter.input.web.member

import com.ieum.member.application.port.input.RegisterMemberCommand
import com.ieum.member.domain.member.OAuthIdentity
import com.ieum.member.domain.member.OAuthProvider

data class RegisterMemberRequest(
    val nickname: String,
    val profileImage: String?,
    val provider: OAuthProvider,
    val providerUserId: String,
) {
    fun toCommand(): RegisterMemberCommand =
        RegisterMemberCommand(nickname, profileImage, OAuthIdentity(provider, providerUserId))
}

data class ChangeNicknameRequest(
    val nickname: String,
)
