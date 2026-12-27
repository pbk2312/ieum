package com.ieum.member.adapter.input.web.auth

import org.springframework.http.ResponseCookie
import org.springframework.stereotype.Component
import java.time.Duration

@Component
class AuthCookies(
    private val properties: AuthWebProperties,
) {
    fun refreshToken(
        value: String,
        validity: Duration,
    ): ResponseCookie = cookie(REFRESH_TOKEN, value, REFRESH_TOKEN_PATH, "Strict", validity)

    fun expiredRefreshToken(): ResponseCookie = refreshToken("", Duration.ZERO)

    /** 네이버에서 돌아오는 요청에도 실려야 하므로 Strict 를 쓸 수 없다. */
    fun state(value: String): ResponseCookie = cookie(STATE, value, STATE_PATH, "Lax", STATE_VALIDITY)

    fun expiredState(): ResponseCookie = cookie(STATE, "", STATE_PATH, "Lax", Duration.ZERO)

    private fun cookie(
        name: String,
        value: String,
        path: String,
        sameSite: String,
        maxAge: Duration,
    ): ResponseCookie =
        ResponseCookie
            .from(name, value)
            .httpOnly(true)
            .secure(properties.cookieSecure)
            .sameSite(sameSite)
            .path(path)
            .maxAge(maxAge)
            .build()

    companion object {
        const val REFRESH_TOKEN = "refresh_token"
        const val STATE = "oauth_state"
        private const val REFRESH_TOKEN_PATH = "/api/auth"
        private const val STATE_PATH = "/api/auth/oauth2/naver"
        private val STATE_VALIDITY = Duration.ofMinutes(5)
    }
}
