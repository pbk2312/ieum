package com.ieum.member.adapter.input.web.member

import com.ieum.member.TestJwtKeyConfig
import com.ieum.member.application.port.input.ChangeNicknameUseCase
import com.ieum.member.application.port.input.GetMemberUseCase
import com.ieum.member.application.port.input.WithdrawMemberUseCase
import com.ieum.member.config.SecurityConfig
import com.ieum.member.domain.member.Member
import com.ieum.member.domain.member.MemberStatus
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.time.Instant

@WebMvcTest(MemberController::class, TemporaryMemberController::class)
@Import(SecurityConfig::class, TestJwtKeyConfig::class)
@ActiveProfiles("production")
@TestPropertySource(
    properties = [
        "NAVER_CLIENT_ID=test-client-id",
        "NAVER_CLIENT_SECRET=test-client-secret",
        "NAVER_REDIRECT_URI=https://api.ieum.example.com/callback",
        "LOGIN_REDIRECT_URI=https://ieum.example.com/login/callback",
    ],
)
class TemporaryMemberApiProfileTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @MockitoBean
    private lateinit var getMemberUseCase: GetMemberUseCase

    @MockitoBean
    private lateinit var changeNicknameUseCase: ChangeNicknameUseCase

    @MockitoBean
    private lateinit var withdrawMemberUseCase: WithdrawMemberUseCase

    @Test
    fun `local 과 test 가 아니면 인증 없는 회원 생성 API 를 등록하지 않는다`() {
        mockMvc
            .post("/api/members") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"nickname":"이음","provider":"NAVER","providerUserId":"naver-1"}"""
            }.andExpect { status { isNotFound() } }
    }

    @Test
    fun `내 정보 API 는 모든 프로필에서 인증을 요구한다`() {
        mockMvc.delete("/api/members/me").andExpect { status { isUnauthorized() } }
        mockMvc
            .delete("/api/members/me") { with(jwt().jwt { it.subject("1") }) }
            .andExpect { status { isNoContent() } }
    }

    @Test
    fun `회원 조회는 모든 프로필에서 인증 없이 동작한다`() {
        val now = Instant.parse("2026-12-27T00:00:00Z")
        given(getMemberUseCase.getById(1)).willReturn(Member.restore(1, "이음", null, MemberStatus.ACTIVE, now, now))

        mockMvc.get("/api/members/1").andExpect {
            status { isOk() }
            jsonPath("$.data.nickname") { value("이음") }
        }
    }
}
