package com.ieum.member.adapter.input.web.auth

import com.ieum.member.application.port.output.OAuthClient
import com.ieum.member.application.port.output.OAuthUserProfile
import com.ieum.member.domain.auth.OAuthLoginException
import com.ieum.member.domain.member.OAuthIdentity
import com.ieum.member.domain.member.OAuthProvider
import com.ieum.member.support.IntegrationTest
import com.jayway.jsonpath.JsonPath
import jakarta.servlet.http.Cookie
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.options
import org.springframework.test.web.servlet.post
import java.net.URI
import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

@IntegrationTest
@Import(AuthApiTest.FakeNaver::class)
@ExtendWith(OutputCaptureExtension::class)
class AuthApiTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    @Test
    fun `로그인을 시작하면 state 쿠키를 심고 네이버로 보낸다`() {
        val response =
            mockMvc
                .get(START)
                .andExpect { status { isFound() } }
                .andReturn()
                .response

        val state = requireNotNull(response.getCookie("oauth_state"))
        assertThat(response.redirectedUrl).endsWith("state=${state.value}")
        assertThat(response.setCookie("oauth_state"))
            .contains("HttpOnly", "Secure", "SameSite=Lax", "Path=/api/auth/oauth2/naver", "Max-Age=300")
    }

    @Test
    fun `로그인하면 토큰을 URL 이 아닌 쿠키로 전달하고 state 를 지운다`(output: CapturedOutput) {
        val response = callback(newUser())

        val token = requireNotNull(response.getCookie("refresh_token")).value
        assertThat(response.redirectedUrl).isEqualTo(FRONTEND)
        assertThat(response.setCookie("refresh_token"))
            .contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api/auth;", "Max-Age=1209600")
        assertThat(response.setCookie("oauth_state")).contains("Max-Age=0")
        assertThat(jdbcTemplate.queryForList("SELECT token_hash FROM refresh_tokens", String::class.java))
            .isNotEmpty()
            .doesNotContain(token)
        assertThat(output.all).doesNotContain(token)
    }

    @Test
    fun `로그인하고 재발급한 Access Token 으로 내 정보를 바꾸고 다시 로그인하면 같은 회원이다`() {
        val user = newUser()
        val first = refresh(login(user)).andReturn().response
        val memberId = subjectOf(first)

        mockMvc
            .get("/api/members/$memberId")
            .andExpect { jsonPath("$.data.nickname") { value("네이버이름") } }
        val second = refresh(login(user)).andReturn().response

        assertThat(subjectOf(second)).isEqualTo(memberId)
        assertThat(first.getHeader("Cache-Control")).contains("no-store")
    }

    @Test
    fun `같은 계정의 첫 로그인이 동시에 와도 회원은 한 명이다`() {
        val user = newUser()

        val responses = concurrently { callback(user) }

        assertThat(responses.map { it.redirectedUrl }).containsOnly(FRONTEND)
        val count =
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM member_oauth_accounts WHERE provider_user_id = ?",
                Int::class.java,
                user,
            )
        assertThat(count).isEqualTo(1)
    }

    @Test
    fun `실패하면 이유만 붙여 프론트엔드로 보내고 토큰을 주지 않는다`() {
        assertLoginFails("invalid_state", "code=${newUser()}&state=other")
        assertLoginFails("invalid_state", "code=${newUser()}&state=state", cookie = null)
        assertLoginFails("cancelled", "error=access_denied&state=state")
        assertLoginFails("login_failed", "code=$INVALID_CODE&state=state")
        assertLoginFails("login_failed", "code=$UNEXPECTED&state=state")
    }

    @Test
    fun `재발급한 뒤 이전 토큰을 쓰면 새 토큰까지 폐기한다`() {
        val old = login()
        val current = refresh(old).andExpect { status { isOk() } }.refreshCookie()

        refresh(old).andExpect {
            status { isUnauthorized() }
            jsonPath("$.success") { value(false) }
            jsonPath("$.error.code") { value("UNAUTHORIZED") }
            cookie { maxAge("refresh_token", 0) }
        }

        refresh(current).andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `같은 토큰으로 동시에 재발급하면 한 번만 성공한다`() {
        val token = login()

        val statuses = concurrently { refresh(token).andReturn().response.status }

        assertThat(statuses).containsExactlyInAnyOrder(200, 401)
    }

    @Test
    fun `이전 토큰의 재사용과 로그아웃이 겹쳐도 서버 오류가 나지 않는다`() {
        repeat(30) {
            val old = login()
            val current = refresh(old).refreshCookie()
            val requests =
                listOf(
                    { refresh(old).andReturn().response.status },
                    {
                        mockMvc
                            .post(LOGOUT) { cookie(current) }
                            .andReturn()
                            .response.status
                    },
                )
            val next = AtomicInteger()

            val statuses = concurrently { requests[next.getAndIncrement()]() }

            assertThat(statuses).containsExactlyInAnyOrder(401, 204)
        }
    }

    @Test
    fun `쿠키가 없거나 만료된 토큰이면 재발급할 수 없다`() {
        mockMvc.post(REFRESH).andExpect { status { isUnauthorized() } }

        val token = login()
        jdbcTemplate.update(
            "UPDATE refresh_tokens SET expires_at = '2020-01-01' WHERE token_hash = SHA2(?, 256)",
            token.value,
        )
        refresh(token).andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `로그아웃하면 쿠키를 지우고 재발급할 수 없다`() {
        val token = login()

        mockMvc.post(LOGOUT) { cookie(token) }.andExpect {
            status { isNoContent() }
            cookie { maxAge("refresh_token", 0) }
        }

        refresh(token).andExpect { status { isUnauthorized() } }
        mockMvc.post(LOGOUT).andExpect { status { isNoContent() } }
    }

    @Test
    fun `탈퇴하면 다른 기기의 토큰도 쓸 수 없다`() {
        val user = newUser()
        val otherDevice = login(user)
        val accessToken = accessTokenOf(refresh(login(user)).andReturn().response)

        mockMvc
            .delete("/api/members/me") { header("Authorization", "Bearer $accessToken") }
            .andExpect { status { isNoContent() } }

        refresh(otherDevice).andExpect { status { isUnauthorized() } }
        val active =
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM refresh_tokens WHERE token_hash = SHA2(?, 256) AND revoked_at IS NULL",
                Int::class.java,
                otherDevice.value,
            )
        assertThat(active).isZero()
    }

    @Test
    fun `잘못된 Access Token 이 헤더에 남아 있어도 재발급할 수 있다`() {
        val token = login()

        mockMvc
            .post(REFRESH) {
                cookie(token)
                header("Authorization", "Bearer expired")
            }.andExpect { status { isOk() } }
    }

    @Test
    fun `허용하지 않은 Origin 은 쿠키가 있어도 실행하지 않는다`() {
        val token = login()

        listOf(REFRESH, LOGOUT).forEach { path ->
            mockMvc
                .post(path) {
                    cookie(token)
                    header("Origin", "https://evil.example.com")
                }.andExpect { status { isForbidden() } }
        }

        mockMvc
            .post(REFRESH) {
                cookie(token)
                header("Origin", "https://ieum.example.com")
            }.andExpect {
                status { isOk() }
                header { string("Access-Control-Allow-Origin", "https://ieum.example.com") }
                header { string("Access-Control-Allow-Credentials", "true") }
            }
    }

    @Test
    fun `프론트엔드의 사전 요청을 허용한다`() {
        mockMvc
            .options("/api/members/me") {
                header("Origin", "https://ieum.example.com")
                header("Access-Control-Request-Method", "PATCH")
                header("Access-Control-Request-Headers", "authorization,content-type")
            }.andExpect { status { isOk() } }
    }

    private fun assertLoginFails(
        error: String,
        query: String,
        cookie: Cookie? = Cookie("oauth_state", "state"),
    ) {
        val response =
            mockMvc.get("$CALLBACK?$query") { cookie?.let { cookie(it) } }.andReturn().response
        assertThat(response.status).isEqualTo(302)
        assertThat(response.redirectedUrl).isEqualTo("$FRONTEND?error=$error")
        assertThat(response.getCookie("refresh_token")).isNull()
        assertThat(response.setCookie("oauth_state")).contains("Max-Age=0")
    }

    /** 가짜 네이버는 인가 코드를 그대로 사용자 ID 로 쓴다. */
    private fun callback(user: String): MockHttpServletResponse =
        mockMvc
            .get("$CALLBACK?code=$user&state=state") { cookie(Cookie("oauth_state", "state")) }
            .andReturn()
            .response

    private fun login(user: String = newUser()): Cookie = requireNotNull(callback(user).getCookie("refresh_token"))

    private fun refresh(token: Cookie): ResultActionsDsl = mockMvc.post(REFRESH) { cookie(token) }

    private fun ResultActionsDsl.refreshCookie(): Cookie =
        requireNotNull(andReturn().response.getCookie("refresh_token"))

    private fun MockHttpServletResponse.setCookie(name: String): String =
        getHeaders("Set-Cookie").single { it.startsWith("$name=") }

    private fun accessTokenOf(response: MockHttpServletResponse): String =
        JsonPath.read(response.contentAsString, "$.data.accessToken")

    private fun subjectOf(response: MockHttpServletResponse): String {
        val payload = accessTokenOf(response).split(".")[1]
        return JsonPath.read(
            java.util.Base64
                .getUrlDecoder()
                .decode(payload)
                .decodeToString(),
            "$.sub",
        )
    }

    private fun <T> concurrently(action: () -> T): List<T> {
        val barrier = CyclicBarrier(2)
        return Executors.newFixedThreadPool(2).use { executor ->
            List(2) {
                executor.submit<T> {
                    barrier.await()
                    action()
                }
            }.map { it.get() }
        }
    }

    private fun newUser(): String = UUID.randomUUID().toString()

    @TestConfiguration
    class FakeNaver {
        @Bean
        @Primary
        fun fakeOAuthClient(): OAuthClient =
            object : OAuthClient {
                override fun authorizationUri(state: String) = URI("https://nid.example.com/authorize?state=$state")

                override fun fetchUserProfile(
                    code: String,
                    state: String,
                ): OAuthUserProfile {
                    if (code == INVALID_CODE) {
                        throw OAuthLoginException(OAuthLoginException.Reason.FAILED, "잘못된 코드")
                    }
                    check(code != UNEXPECTED) { "예상하지 못한 오류" }
                    return OAuthUserProfile(OAuthIdentity(OAuthProvider.NAVER, code), "네이버이름", null)
                }
            }
    }

    private companion object {
        const val START = "/api/auth/oauth2/naver"
        const val CALLBACK = "$START/callback"
        const val REFRESH = "/api/auth/refresh"
        const val LOGOUT = "/api/auth/logout"
        const val FRONTEND = "https://ieum.example.com/login/callback"
        const val INVALID_CODE = "invalid-code"
        const val UNEXPECTED = "unexpected"
    }
}
