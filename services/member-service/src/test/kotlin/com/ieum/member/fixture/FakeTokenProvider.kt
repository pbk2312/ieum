package com.ieum.member.fixture

import com.ieum.member.application.port.output.AccessToken
import com.ieum.member.application.port.output.TokenProvider
import java.time.Duration

class FakeTokenProvider : TokenProvider {
    override fun issueAccessToken(memberId: Long) = AccessToken("access-$memberId", Duration.ofMinutes(15))
}
