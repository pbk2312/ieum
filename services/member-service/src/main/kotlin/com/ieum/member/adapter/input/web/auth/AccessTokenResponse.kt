package com.ieum.member.adapter.input.web.auth

import com.ieum.member.application.port.output.AccessToken

/** [expiresIn] 은 남은 시간(초)이다. */
class AccessTokenResponse(
    val accessToken: String,
    val expiresIn: Long,
) {
    companion object {
        fun from(token: AccessToken): AccessTokenResponse = AccessTokenResponse(token.value, token.validity.toSeconds())
    }
}
