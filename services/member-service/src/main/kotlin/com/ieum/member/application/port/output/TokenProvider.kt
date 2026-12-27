package com.ieum.member.application.port.output

import java.time.Duration

interface TokenProvider {
    fun issueAccessToken(memberId: Long): AccessToken
}

/** 로그에 남지 않도록 data class 로 만들지 않는다. */
class AccessToken(
    val value: String,
    val validity: Duration,
)
