package com.ieum.member.application.service

import com.ieum.member.application.port.input.RegisterMemberCommand
import com.ieum.member.domain.exception.BusinessException
import com.ieum.member.domain.exception.ErrorCode
import com.ieum.member.domain.member.DuplicateOAuthAccountException
import com.ieum.member.domain.member.MemberStatus
import com.ieum.member.domain.member.OAuthIdentity
import com.ieum.member.domain.member.OAuthProvider
import com.ieum.member.fixture.FakeMemberOAuthAccountRepository
import com.ieum.member.fixture.FakeMemberRepository
import com.ieum.member.fixture.FakeRefreshTokenRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class MemberServiceTest {
    private val members = FakeMemberRepository()
    private val accounts = FakeMemberOAuthAccountRepository()
    private val service =
        MemberService(
            members,
            accounts,
            FakeRefreshTokenRepository(),
            Clock.fixed(Instant.parse("2026-12-27T00:00:00.123456789Z"), ZoneOffset.UTC),
        )

    @Test
    fun `회원을 생성하면 OAuth 계정도 연결한다`() {
        val member = service.register(command())

        assertThat(member.nickname).isEqualTo("이음")
        assertThat(member.status).isEqualTo(MemberStatus.ACTIVE)
        assertThat(accounts.findByIdentity(IDENTITY)?.memberId).isEqualTo(member.id)
    }

    @Test
    fun `생성 시각은 DB 정밀도인 마이크로초로 맞춘다`() {
        val member = service.register(command())

        assertThat(member.createdAt).isEqualTo(Instant.parse("2026-12-27T00:00:00.123456Z"))
    }

    @Test
    fun `이미 가입된 OAuth 계정으로는 회원을 생성할 수 없다`() {
        service.register(command())

        assertThrows<DuplicateOAuthAccountException> { service.register(command(nickname = "다른회원")) }

        assertThat(members.count).isEqualTo(1)
    }

    @Test
    fun `ID 로 회원을 조회한다`() {
        val id = register()

        assertThat(service.getById(id).nickname).isEqualTo("이음")
    }

    @Test
    fun `존재하지 않는 회원은 조회할 수 없다`() {
        assertNotFound { service.getById(UNKNOWN_ID) }
    }

    @Test
    fun `OAuth 계정으로 회원을 조회한다`() {
        val id = register()

        assertThat(service.getByOAuthIdentity(IDENTITY).id).isEqualTo(id)
    }

    @Test
    fun `연결되지 않은 OAuth 계정으로는 조회할 수 없다`() {
        assertNotFound { service.getByOAuthIdentity(IDENTITY) }
    }

    @Test
    fun `닉네임을 바꾸면 저장된다`() {
        val id = register()

        service.changeNickname(id, "새이름")

        assertThat(service.getById(id).nickname).isEqualTo("새이름")
    }

    @Test
    fun `존재하지 않는 회원은 닉네임 변경과 탈퇴를 할 수 없다`() {
        assertNotFound { service.changeNickname(UNKNOWN_ID, "새이름") }
        assertNotFound { service.withdraw(UNKNOWN_ID) }
    }

    @Test
    fun `탈퇴하면 회원은 남고 OAuth 연결은 삭제된다`() {
        val id = register()

        service.withdraw(id)

        assertThat(service.getById(id).status).isEqualTo(MemberStatus.WITHDRAWN)
        assertThat(accounts.findByIdentity(IDENTITY)).isNull()
    }

    @Test
    fun `탈퇴 후 같은 OAuth 계정으로 가입하면 새 회원이 된다`() {
        val withdrawnId = register()
        service.withdraw(withdrawnId)

        val rejoined = service.register(command())

        assertThat(rejoined.id).isNotEqualTo(withdrawnId)
        assertThat(service.getById(withdrawnId).status).isEqualTo(MemberStatus.WITHDRAWN)
    }

    private fun register(): Long = requireNotNull(service.register(command()).id)

    private fun command(nickname: String = "이음") = RegisterMemberCommand(nickname, profileImage = null, IDENTITY)

    private fun assertNotFound(block: () -> Unit) {
        assertThat(assertThrows<BusinessException> { block() }.errorCode).isEqualTo(ErrorCode.NOT_FOUND)
    }

    private companion object {
        const val UNKNOWN_ID = 999L
        val IDENTITY = OAuthIdentity(OAuthProvider.NAVER, "naver-1")
    }
}
