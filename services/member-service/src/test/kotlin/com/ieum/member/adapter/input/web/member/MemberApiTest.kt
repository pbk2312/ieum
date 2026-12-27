package com.ieum.member.adapter.input.web.member

import com.ieum.member.application.port.output.TokenProvider
import com.ieum.member.support.IntegrationTest
import com.jayway.jsonpath.JsonPath
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors

@IntegrationTest
class MemberApiTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jdbcTemplate: JdbcTemplate,
    @Autowired private val tokenProvider: TokenProvider,
) {
    @Test
    fun `회원을 생성하면 201 과 조회 경로를 반환한다`() {
        val response =
            register(newProviderUserId(), profileImage = "https://example.com/a.png")
                .andExpect {
                    status { isCreated() }
                    jsonPath("$.success") { value(true) }
                    jsonPath("$.data.nickname") { value("이음") }
                    jsonPath("$.data.profileImage") { value("https://example.com/a.png") }
                    jsonPath("$.data.status") { value("ACTIVE") }
                    jsonPath("$.data.createdAt") { exists() }
                    jsonPath("$.data.updatedAt") { exists() }
                    jsonPath("$.data.providerUserId") { doesNotExist() }
                }.andReturn()
                .response

        mockMvc.get(requireNotNull(response.getHeader("Location"))).andExpect {
            status { isOk() }
            jsonPath("$.data.id") { value(JsonPath.read<Number>(response.contentAsString, "$.data.id")) }
            jsonPath("$.data.nickname") { value("이음") }
            jsonPath("$.data.profileImage") { value("https://example.com/a.png") }
            jsonPath("$.data.status") { value("ACTIVE") }
            jsonPath("$.data.createdAt") { doesNotExist() }
            jsonPath("$.data.updatedAt") { doesNotExist() }
        }
    }

    @Test
    fun `이미 가입된 OAuth 계정이면 409 다`() {
        val providerUserId = newProviderUserId()
        register(providerUserId).andExpect { status { isCreated() } }

        register(providerUserId).andExpect {
            status { isConflict() }
            jsonPath("$.success") { value(false) }
            jsonPath("$.error.code") { value("CONFLICT") }
            jsonPath("$.error.message") { value("이미 가입된 OAuth 계정입니다.") }
        }
    }

    @Test
    fun `같은 OAuth 계정으로 동시에 가입하면 한 회원만 남는다`() {
        val providerUserId = newProviderUserId()
        val nickname = "동시${providerUserId.take(12)}"
        val barrier = CyclicBarrier(2)

        val statuses =
            Executors.newFixedThreadPool(2).use { executor ->
                List(2) {
                    executor.submit<Int> {
                        barrier.await()
                        register(providerUserId, nickname).andReturn().response.status
                    }
                }.map { it.get() }
            }

        assertThat(statuses).containsExactlyInAnyOrder(201, 409)
        val count =
            jdbcTemplate.queryForObject("SELECT COUNT(*) FROM members WHERE nickname = ?", Int::class.java, nickname)
        assertThat(count).isEqualTo(1)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            """{"nickname":"가","provider":"NAVER","providerUserId":"invalid"}""",
            """{"nickname":"이음","provider":"NAVER","providerUserId":" "}""",
            """{"nickname":"이음","provider":"UNKNOWN","providerUserId":"invalid"}""",
            """{"nickname":"이음","provider":"NAVER"}""",
            """{"nickname":"이음","provider":"NAVER","providerUserId":"invalid","profileImage":"javascript:alert(1)"}""",
        ],
    )
    fun `생성 요청이 올바르지 않으면 400 이다`(body: String) {
        mockMvc
            .post("/api/members") {
                contentType = MediaType.APPLICATION_JSON
                content = body
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.success") { value(false) }
            }
    }

    @Test
    fun `없는 회원을 조회하면 404 다`() {
        mockMvc.get("/api/members/0").andExpect {
            status { isNotFound() }
            jsonPath("$.error.code") { value("NOT_FOUND") }
            jsonPath("$.error.message") { value("회원을 찾을 수 없습니다.") }
        }
    }

    @Test
    fun `회원 ID 가 숫자가 아니면 400 이다`() {
        mockMvc.get("/api/members/abc").andExpect { status { isBadRequest() } }
    }

    @Test
    fun `닉네임을 변경한다`() {
        val memberId = registerMember()

        changeNickname(memberId, "새이름").andExpect {
            status { isOk() }
            jsonPath("$.data.id") { value(memberId) }
            jsonPath("$.data.nickname") { value("새이름") }
            jsonPath("$.data.updatedAt") { exists() }
        }

        mockMvc.get("/api/members/$memberId").andExpect { jsonPath("$.data.nickname") { value("새이름") } }
    }

    @Test
    fun `잘못된 닉네임으로 변경하면 400 이다`() {
        changeNickname(registerMember(), "가").andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("INVALID_INPUT") }
        }
    }

    @Test
    fun `Access Token 이 없거나 잘못되면 공통 형식의 401 이다`() {
        mockMvc
            .patch("/api/members/me") {
                header("X-Temporary-Member-Id", registerMember())
                contentType = MediaType.APPLICATION_JSON
                content = """{"nickname":"새이름"}"""
            }.andExpect {
                status { isUnauthorized() }
                jsonPath("$.success") { value(false) }
                jsonPath("$.error.code") { value("UNAUTHORIZED") }
            }
        mockMvc.delete("/api/members/me") { header("Authorization", "Bearer invalid") }.andExpect {
            status { isUnauthorized() }
            jsonPath("$.error.code") { value("UNAUTHORIZED") }
        }
    }

    @Test
    fun `없는 회원은 닉네임 변경과 탈퇴가 404 다`() {
        changeNickname(0, "새이름").andExpect { status { isNotFound() } }
        withdraw(0).andExpect { status { isNotFound() } }
    }

    @Test
    fun `탈퇴하면 비식별화된 회원으로 조회된다`() {
        val memberId = registerMember()

        withdraw(memberId).andExpect {
            status { isNoContent() }
            content { string("") }
        }

        mockMvc.get("/api/members/$memberId").andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("WITHDRAWN") }
            jsonPath("$.data.nickname") { value("탈퇴한 회원") }
            jsonPath("$.data.profileImage") { value(null) }
            jsonPath("$.data.createdAt") { doesNotExist() }
            jsonPath("$.data.updatedAt") { doesNotExist() }
        }
    }

    @Test
    fun `탈퇴한 회원은 닉네임 변경과 재탈퇴가 409 다`() {
        val memberId = registerMember()
        withdraw(memberId)

        changeNickname(memberId, "새이름").andExpect { status { isConflict() } }
        withdraw(memberId).andExpect { status { isConflict() } }
    }

    @Test
    fun `탈퇴 후 같은 OAuth 계정으로 가입하면 새 회원 ID 를 받는다`() {
        val providerUserId = newProviderUserId()
        val withdrawnId = registerMember(providerUserId)
        withdraw(withdrawnId)

        assertThat(registerMember(providerUserId)).isNotEqualTo(withdrawnId)
    }

    private fun registerMember(providerUserId: String = newProviderUserId()): Long {
        val body =
            register(providerUserId)
                .andExpect { status { isCreated() } }
                .andReturn()
                .response.contentAsString
        return JsonPath.read<Number>(body, "$.data.id").toLong()
    }

    private fun register(
        providerUserId: String,
        nickname: String = "이음",
        profileImage: String = "https://example.com/profile.png",
    ): ResultActionsDsl =
        mockMvc.post("/api/members") {
            contentType = MediaType.APPLICATION_JSON
            content =
                """
                {
                  "nickname": "$nickname",
                  "profileImage": "$profileImage",
                  "provider": "NAVER",
                  "providerUserId": "$providerUserId"
                }
                """
        }

    private fun changeNickname(
        memberId: Long,
        nickname: String,
    ): ResultActionsDsl =
        mockMvc.patch("/api/members/me") {
            header("Authorization", bearer(memberId))
            contentType = MediaType.APPLICATION_JSON
            content = """{"nickname":"$nickname"}"""
        }

    private fun withdraw(memberId: Long): ResultActionsDsl =
        mockMvc.delete("/api/members/me") { header("Authorization", bearer(memberId)) }

    private fun bearer(memberId: Long): String = "Bearer ${tokenProvider.issueAccessToken(memberId).value}"

    private fun newProviderUserId(): String = UUID.randomUUID().toString()
}
