package com.ieum.member.application.service

import com.ieum.member.application.port.input.OAuthLoginCommand
import com.ieum.member.application.port.input.RegisterMemberCommand
import com.ieum.member.application.port.input.RegisterMemberUseCase
import com.ieum.member.application.port.output.AccessToken
import com.ieum.member.application.port.output.OAuthClient
import com.ieum.member.application.port.output.OAuthUserProfile
import com.ieum.member.application.port.output.TokenProvider
import com.ieum.member.domain.auth.OAuthLoginException
import com.ieum.member.domain.auth.OAuthLoginException.Reason
import com.ieum.member.domain.member.Member
import com.ieum.member.domain.member.OAuthIdentity
import com.ieum.member.domain.member.OAuthProvider
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import java.net.URI
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class OAuthLoginServiceTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-27T00:00:00Z"), ZoneOffset.UTC)
    private val members = FakeMemberRepository()
    private val accounts = FakeMemberOAuthAccountRepository()
    private val refreshTokens = FakeRefreshTokenRepository()
    private val client = StubOAuthClient()
    private val memberService = MemberService(members, accounts, refreshTokens, clock)
    private val service = service(memberService)

    @Test
    fun `로그인을 시작할 때마다 새 state 를 인증 주소에 담는다`() {
        val first = service.start()
        val second = service.start()

        assertThat(first.authorizationUri.toString()).endsWith(first.state)
        assertThat(first.state).hasSizeGreaterThanOrEqualTo(43).isNotEqualTo(second.state)
    }

    @Test
    fun `처음 로그인하면 네이버 정보로 회원을 만들고 토큰을 발급한다`() {
        client.profile = profile(nickname = "네이버이름", profileImage = "https://example.com/a.png")

        val token = service.login(command())

        val member = loggedInMember()
        assertThat(member.nickname).isEqualTo("네이버이름")
        assertThat(member.profileImage).isEqualTo("https://example.com/a.png")
        assertThat(refreshTokens.all.single().memberId).isEqualTo(member.id)
        assertThat(token.value).isNotBlank()
    }

    @Test
    fun `다시 로그인하면 같은 회원을 쓰고 이음에서 바꾼 정보를 유지한다`() {
        service.login(command())
        val id = requireNotNull(loggedInMember().id)
        memberService.changeNickname(id, "바꾼이름")
        client.profile = profile(nickname = "네이버새이름", profileImage = "https://example.com/new.png")

        service.login(command())

        assertThat(members.count).isEqualTo(1)
        assertThat(loggedInMember().nickname).isEqualTo("바꾼이름")
        assertThat(loggedInMember().profileImage).isNull()
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ["", "가", "스무자를훌쩍넘어서저장할수없는아주아주긴닉네임"])
    fun `닉네임이 없거나 규칙에 맞지 않으면 만들어서 가입시킨다`(nickname: String?) {
        client.profile = profile(nickname = nickname)

        service.login(command())

        assertThat(loggedInMember().nickname).matches("이음회원-[0-9a-f]{8}")
    }

    @Test
    fun `프로필 이미지가 규칙에 맞지 않으면 비워 두고 가입시킨다`() {
        client.profile = profile(profileImage = "javascript:alert(1)")

        service.login(command())

        assertThat(loggedInMember().profileImage).isNull()
    }

    @Test
    fun `동시에 가입한 요청에 밀리면 먼저 가입한 회원으로 로그인한다`() {
        val overtaken =
            object : RegisterMemberUseCase {
                override fun register(command: RegisterMemberCommand): Member {
                    memberService.register(command)
                    return memberService.register(command)
                }
            }

        service(overtaken).login(command())

        assertThat(members.count).isEqualTo(1)
        assertThat(refreshTokens.all.single().memberId).isEqualTo(loggedInMember().id)
    }

    @ParameterizedTest
    @CsvSource(value = ["NULL, state", "'', ''", "state, NULL", "state, other"], nullValues = ["NULL"])
    fun `state 가 없거나 다르면 네이버를 호출하지 않고 거부한다`(
        expected: String?,
        actual: String?,
    ) {
        assertFails(Reason.INVALID_STATE, OAuthLoginCommand(expected, actual, "code", error = null))
        assertThat(client.calls).isZero()
    }

    @Test
    fun `사용자가 취소하면 네이버를 호출하지 않는다`() {
        assertFails(Reason.CANCELLED, command(code = null, error = "access_denied"))
        assertThat(client.calls).isZero()
    }

    @Test
    fun `인가 코드가 없거나 다른 오류가 오면 실패한다`() {
        assertFails(Reason.FAILED, command(code = null))
        assertFails(Reason.FAILED, command(error = "server_error"))
        assertThat(client.calls).isZero()
    }

    @Test
    fun `네이버가 보낸 오류 코드를 로그용 메시지에 남긴다`() {
        assertThat(failureMessage(command(code = null, error = "server_error"))).contains("error=server_error")
        assertThat(failureMessage(command(code = null))).contains("인가 코드가 없습니다")
    }

    @Test
    fun `오류 코드는 길이와 문자를 제한해 남긴다`() {
        val message = failureMessage(command(code = null, error = "a\r\nb " + "c".repeat(100)))

        assertThat(message).contains("error=a??b?").doesNotContain("\r", "\n", "c".repeat(41))
    }

    @Test
    fun `네이버 호출이 실패하면 회원과 토큰을 만들지 않는다`() {
        client.profile = null

        assertFails(Reason.FAILED, command())

        assertThat(members.count).isZero()
        assertThat(refreshTokens.all).isEmpty()
    }

    private fun service(registerMemberUseCase: RegisterMemberUseCase): OAuthLoginService {
        val tokenProvider =
            object : TokenProvider {
                override fun issueAccessToken(memberId: Long) = AccessToken("access", Duration.ofMinutes(15))
            }
        val authTokenService = AuthTokenService(refreshTokens, members, tokenProvider, clock)
        return OAuthLoginService(client, accounts, registerMemberUseCase, authTokenService)
    }

    private fun loggedInMember(): Member = memberService.getByOAuthIdentity(IDENTITY)

    private fun command(
        code: String? = "code",
        error: String? = null,
    ) = OAuthLoginCommand("state", "state", code, error)

    private fun assertFails(
        reason: Reason,
        command: OAuthLoginCommand,
    ) {
        assertThat(assertThrows<OAuthLoginException> { service.login(command) }.reason).isEqualTo(reason)
    }

    private fun failureMessage(command: OAuthLoginCommand): String =
        assertThrows<OAuthLoginException> { service.login(command) }.message

    private class StubOAuthClient : OAuthClient {
        var profile: OAuthUserProfile? = profile()
        var calls = 0

        override fun authorizationUri(state: String): URI = URI("https://provider.example.com/?state=$state")

        override fun fetchUserProfile(
            code: String,
            state: String,
        ): OAuthUserProfile {
            calls++
            return profile ?: throw OAuthLoginException(Reason.FAILED, "실패")
        }
    }

    private companion object {
        val IDENTITY = OAuthIdentity(OAuthProvider.NAVER, "naver-1")

        fun profile(
            nickname: String? = "이음",
            profileImage: String? = null,
        ) = OAuthUserProfile(IDENTITY, nickname, profileImage)
    }
}
