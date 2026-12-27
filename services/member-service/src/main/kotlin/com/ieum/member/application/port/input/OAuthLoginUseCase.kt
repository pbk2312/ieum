package com.ieum.member.application.port.input

import java.net.URI

interface OAuthLoginUseCase {
    fun start(): OAuthLoginStart

    /** 로그인에 실패하면 `OAuthLoginException` 을 던진다. */
    fun login(command: OAuthLoginCommand): IssuedRefreshToken
}

/** [state] 는 로그인을 시작한 브라우저만 갖고 있어야 한다. */
class OAuthLoginStart(
    val authorizationUri: URI,
    val state: String,
)

/** [expectedState] 는 브라우저에 맡긴 값이고 나머지는 제공자가 콜백으로 보낸 값이다. */
class OAuthLoginCommand(
    val expectedState: String?,
    val state: String?,
    val code: String?,
    val error: String?,
)
