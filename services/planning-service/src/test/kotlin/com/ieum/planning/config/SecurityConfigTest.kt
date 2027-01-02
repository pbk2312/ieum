package com.ieum.planning.config

import com.ieum.planning.accessToken
import com.ieum.planning.newRsaKeyPair
import com.ieum.planning.support.IntegrationTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.options
import java.time.Duration
import java.time.Instant

/** 없는 경로는 인증을 통과해야만 404 가 된다. */
@IntegrationTest
class SecurityConfigTest(
    @Autowired private val mockMvc: MockMvc,
) {
    @Test
    fun `유효한 Access Token 은 인증을 통과한다`() {
        mockMvc
            .get(PROTECTED_PATH) { header(HttpHeaders.AUTHORIZATION, "Bearer ${accessToken()}") }
            .andExpect {
                status { isNotFound() }
                jsonPath("$.error.code") { value("NOT_FOUND") }
            }
    }

    @Test
    fun `Access Token 이 없으면 공통 형식의 401 이다`() {
        assertUnauthorized(null)
    }

    @Test
    fun `형식이 깨진 토큰을 거부한다`() {
        assertUnauthorized("not-a-jwt")
    }

    @Test
    fun `다른 키로 서명한 토큰을 거부한다`() {
        assertUnauthorized(accessToken(keyPair = newRsaKeyPair()))
    }

    @Test
    fun `만료된 토큰을 거부한다`() {
        assertUnauthorized(accessToken(issuedAt = Instant.now().minus(Duration.ofMinutes(17))))
    }

    @Test
    fun `다른 발급자의 토큰을 거부한다`() {
        assertUnauthorized(accessToken(issuer = "other"))
    }

    @ParameterizedTest
    @ValueSource(strings = ["/api/v1/health", "/actuator/health", "/v3/api-docs", "/swagger-ui/index.html"])
    fun `상태 확인과 API 문서는 토큰 없이 열린다`(path: String) {
        mockMvc.get(path).andExpect { status { isOk() } }
    }

    @ParameterizedTest
    @ValueSource(strings = ["GET", "POST", "PUT", "PATCH", "DELETE"])
    fun `프론트엔드 Origin 의 사전 요청을 허용한다`(method: String) {
        preflight("https://ieum.example.com", method).andExpect {
            status { isOk() }
            header { string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://ieum.example.com") }
            header { doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS) }
        }
    }

    @Test
    fun `다른 Origin 의 사전 요청을 거부한다`() {
        preflight("https://evil.example.com").andExpect {
            status { isForbidden() }
            header { doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN) }
        }
    }

    private fun assertUnauthorized(token: String?) {
        mockMvc
            .get(PROTECTED_PATH) { token?.let { header(HttpHeaders.AUTHORIZATION, "Bearer $it") } }
            .andExpect {
                status { isUnauthorized() }
                header { string(HttpHeaders.WWW_AUTHENTICATE, "Bearer") }
                content {
                    json(
                        """
                        {"success":false,"data":null,
                         "error":{"code":"UNAUTHORIZED","message":"로그인이 필요합니다."}}
                        """,
                        JsonCompareMode.STRICT,
                    )
                }
            }
    }

    private fun preflight(
        origin: String,
        method: String = "POST",
    ) = mockMvc.options(PROTECTED_PATH) {
        header(HttpHeaders.ORIGIN, origin)
        header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
        header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization")
    }

    private companion object {
        const val PROTECTED_PATH = "/api/not-registered"
    }
}
