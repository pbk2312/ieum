package com.ieum.member.application.service

import com.ieum.member.application.port.output.AccessToken
import com.ieum.member.application.port.output.TokenProvider
import com.ieum.member.domain.auth.InvalidRefreshTokenException
import com.ieum.member.domain.member.Member
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@ExtendWith(OutputCaptureExtension::class)
class AuthTokenServiceTest {
    private val clock = MutableClock(Instant.parse("2026-12-27T00:00:00Z"))
    private val tokens = FakeRefreshTokenRepository()
    private val members = FakeMemberRepository()
    private val tokenProvider =
        object : TokenProvider {
            override fun issueAccessToken(memberId: Long) = AccessToken("access-$memberId", Duration.ofMinutes(15))
        }
    private val service = AuthTokenService(tokens, members, tokenProvider, clock)
    private val memberId = requireNotNull(members.save(Member.create("이음", null, clock.instant())).id)

    @Test
    fun `Refresh Token 은 14일 동안 유효하고 원문은 저장하지 않는다`() {
        val issued = service.startSession(memberId)

        val stored = tokens.all.single()
        assertThat(issued.validity).isEqualTo(Duration.ofDays(14))
        assertThat(stored.expiresAt).isEqualTo(clock.instant().plus(Duration.ofDays(14)))
        assertThat(stored.tokenHash).isNotEqualTo(issued.value).hasSize(64)
    }

    @Test
    fun `재발급하면 Access Token 과 새 Refresh Token 을 받는다`() {
        val first = service.startSession(memberId)

        val refreshed = service.refresh(first.value)

        assertThat(refreshed.accessToken.value).isEqualTo("access-$memberId")
        assertThat(refreshed.refreshToken.value).isNotEqualTo(first.value)
        assertDoesNotThrow { service.refresh(refreshed.refreshToken.value) }
    }

    @Test
    fun `사용한 토큰이 다시 오면 그 로그인에서 나온 토큰만 모두 폐기한다`() {
        val stolen = service.startSession(memberId)
        val otherDevice = service.startSession(memberId)
        val current = service.refresh(stolen.value).refreshToken

        assertInvalid(stolen.value)

        assertInvalid(current.value)
        assertDoesNotThrow { service.refresh(otherDevice.value) }
    }

    @Test
    fun `재사용을 감지하면 회원과 로그인 ID 만 경고로 남긴다`(output: CapturedOutput) {
        val stolen = service.startSession(memberId)
        service.refresh(stolen.value)

        assertInvalid(stolen.value)

        val familyId = tokens.all.first().familyId
        assertThat(output.all).contains("WARN", "memberId=$memberId", "familyId=$familyId")
        assertThat(output.all).doesNotContain(stolen.value, tokens.all.first().tokenHash)
    }

    @Test
    fun `만료 시각이 되면 재발급할 수 없다`() {
        val token = service.startSession(memberId)

        clock.now = clock.now.plus(Duration.ofDays(14))

        assertInvalid(token.value)
    }

    @Test
    fun `없거나 알 수 없는 토큰으로는 재발급할 수 없다`() {
        assertInvalid(null)
        assertInvalid("")
        assertInvalid("unknown")
    }

    @Test
    fun `로그아웃하면 회전된 토큰도 쓸 수 없다`() {
        val current = service.refresh(service.startSession(memberId).value).refreshToken

        service.logout(current.value)

        assertInvalid(current.value)
    }

    @Test
    fun `토큰이 없거나 알 수 없어도 로그아웃은 실패하지 않는다`() {
        assertDoesNotThrow {
            service.logout(null)
            service.logout("unknown")
        }
    }

    @Test
    fun `탈퇴한 회원은 폐기되지 않은 토큰이 있어도 재발급할 수 없다`() {
        val token = service.startSession(memberId)
        val member = requireNotNull(members.findById(memberId))
        member.withdraw(clock.instant())
        members.save(member)

        assertInvalid(token.value)
    }

    private fun assertInvalid(token: String?) {
        assertThrows<InvalidRefreshTokenException> { service.refresh(token) }
    }

    private class MutableClock(
        var now: Instant,
    ) : Clock() {
        override fun instant(): Instant = now

        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this
    }
}
