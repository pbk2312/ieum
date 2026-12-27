package com.ieum.member.application.port.output

import com.ieum.member.domain.member.OAuthIdentity
import java.net.URI

interface OAuthClient {
    fun authorizationUri(state: String): URI

    /** 인가 코드가 잘못됐거나 제공자 호출이 실패하면 `OAuthLoginException` 을 던진다. */
    fun fetchUserProfile(
        code: String,
        state: String,
    ): OAuthUserProfile
}

/** 닉네임과 이미지는 사용자가 제공에 동의하지 않으면 없고, 이음의 규칙에 맞는다는 보장도 없다. */
data class OAuthUserProfile(
    val identity: OAuthIdentity,
    val nickname: String?,
    val profileImage: String?,
)
