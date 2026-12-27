package com.ieum.member.application.port.input

import com.ieum.member.application.port.output.AccessToken
import java.time.Duration

interface RefreshTokenUseCase {
    /** 쓸 수 없는 토큰이면 `InvalidRefreshTokenException` 을 던진다. */
    fun refresh(refreshToken: String?): IssuedTokens
}

/** 토큰 원문을 담는 타입은 로그에 남지 않도록 data class 로 만들지 않는다. */
class IssuedTokens(
    val accessToken: AccessToken,
    val refreshToken: IssuedRefreshToken,
)

class IssuedRefreshToken(
    val value: String,
    val validity: Duration,
)
