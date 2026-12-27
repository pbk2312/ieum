package com.ieum.member.adapter.input.web.member

import com.ieum.member.application.port.input.GetMemberUseCase
import com.ieum.member.domain.member.Member
import com.ieum.member.domain.member.MemberStatus
import org.junit.jupiter.api.Test
import org.mockito.BDDMockito.given
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import java.time.Instant

@WebMvcTest(MemberController::class, TemporaryMemberController::class)
@ActiveProfiles("production")
class TemporaryMemberApiProfileTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @MockitoBean
    private lateinit var getMemberUseCase: GetMemberUseCase

    @Test
    fun `local 과 test 가 아니면 인증 없는 변경 API 를 등록하지 않는다`() {
        mockMvc
            .post("/api/members") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"nickname":"이음","provider":"NAVER","providerUserId":"naver-1"}"""
            }.andExpect { status { isNotFound() } }
        mockMvc
            .patch("/api/members/me") {
                header("X-Temporary-Member-Id", 1)
                contentType = MediaType.APPLICATION_JSON
                content = """{"nickname":"새이름"}"""
            }.andExpect { status { isMethodNotAllowed() } }
        mockMvc
            .delete("/api/members/me") { header("X-Temporary-Member-Id", 1) }
            .andExpect { status { isMethodNotAllowed() } }
    }

    @Test
    fun `회원 조회는 모든 프로필에서 동작한다`() {
        val now = Instant.parse("2026-12-27T00:00:00Z")
        given(getMemberUseCase.getById(1)).willReturn(Member.restore(1, "이음", null, MemberStatus.ACTIVE, now, now))

        mockMvc.get("/api/members/1").andExpect {
            status { isOk() }
            jsonPath("$.data.nickname") { value("이음") }
        }
    }
}
