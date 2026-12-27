package com.ieum.member.adapter.output.external.naver

import com.ieum.member.domain.auth.OAuthLoginException
import com.ieum.member.domain.auth.OAuthLoginException.Reason
import com.ieum.member.domain.member.OAuthIdentity
import com.ieum.member.domain.member.OAuthProvider
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.ResponseCreator
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withException
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import java.net.SocketTimeoutException
import java.net.URI

class NaverOAuthClientTest {
    private val builder = RestClient.builder()
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val client = NaverOAuthClient(builder, properties())

    @Test
    fun `인증 주소의 파라미터를 URL 인코딩한다`() {
        assertThat(client.authorizationUri("a+b&c")).hasToString(
            "https://nid.example.com/authorize?response_type=code&client_id=client-id" +
                "&redirect_uri=http%3A%2F%2Flocalhost%3A8081%2Fcallback&state=a%2Bb%26c",
        )
    }

    @Test
    fun `코드를 토큰으로 바꾸고 사용자 정보를 이음의 모델로 변환한다`() {
        server
            .expect(requestTo(TOKEN_URI))
            .andExpect(method(HttpMethod.POST))
            .andExpect(
                content().formDataContains(
                    mapOf(
                        "grant_type" to "authorization_code",
                        "client_id" to "client-id",
                        "client_secret" to SECRET,
                        "code" to CODE,
                        "state" to "state",
                    ),
                ),
            ).andRespond(json("""{"access_token":"$TOKEN","token_type":"bearer","expires_in":"3600"}"""))
        server
            .expect(requestTo(PROFILE_URI))
            .andExpect(header("Authorization", "Bearer $TOKEN"))
            .andRespond(
                json(
                    """
                    {"resultcode":"00","message":"success","response":{
                      "id":"naver-1","nickname":"이음","profile_image":"https://example.com/a.png",
                      "email":"user@example.com"}}
                    """,
                ),
            )

        val profile = client.fetchUserProfile(CODE, "state")

        assertThat(profile.identity).isEqualTo(OAuthIdentity(OAuthProvider.NAVER, "naver-1"))
        assertThat(profile.nickname).isEqualTo("이음")
        assertThat(profile.profileImage).isEqualTo("https://example.com/a.png")
        server.verify()
    }

    @Test
    fun `닉네임과 이미지가 없어도 사용자 정보를 반환한다`() {
        givenToken()
        givenProfile(json("""{"resultcode":"00","response":{"id":"naver-1"}}"""))

        val profile = client.fetchUserProfile(CODE, "state")

        assertThat(profile.nickname).isNull()
        assertThat(profile.profileImage).isNull()
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            """{"error":"invalid_request","error_description":"no valid data in session"}""",
            """{"access_token":""}""",
            "{}",
            "not json",
        ],
    )
    fun `토큰 응답이 200 이어도 오류이거나 비어 있으면 실패한다`(body: String) {
        server.expect(requestTo(TOKEN_URI)).andRespond(json(body))

        assertFails()
    }

    @Test
    fun `토큰 발급을 거부하면 네이버의 오류 코드를 남긴다`() {
        server.expect(requestTo(TOKEN_URI)).andRespond(json("""{"error":"invalid_request"}"""))

        val exception = assertThrows<OAuthLoginException> { client.fetchUserProfile(CODE, "state") }

        assertThat(exception.message).contains("error=invalid_request")
    }

    @ParameterizedTest
    @ValueSource(ints = [302, 400, 401, 500, 503])
    fun `토큰 API 가 200 이 아니면 실패한다`(status: Int) {
        server.expect(requestTo(TOKEN_URI)).andRespond(withStatus(HttpStatus.valueOf(status)).body(TOKEN))

        assertFails()
    }

    @Test
    fun `네이버가 제때 응답하지 않으면 실패한다`() {
        server.expect(requestTo(TOKEN_URI)).andRespond(withException(SocketTimeoutException("timeout")))

        assertFails()
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            """{"resultcode":"024","message":"Authentication failed"}""",
            """{"resultcode":"00"}""",
            """{"resultcode":"00","response":{"nickname":"이음"}}""",
            """{"resultcode":"00","response":{"id":" "}}""",
            "not json",
        ],
    )
    fun `사용자 정보가 오류이거나 고유 ID 가 없으면 실패한다`(body: String) {
        givenToken()
        givenProfile(json(body))

        assertFails()
    }

    @ParameterizedTest
    @ValueSource(ints = [401, 403, 500])
    fun `사용자 정보 API 가 200 이 아니면 실패한다`(status: Int) {
        givenToken()
        givenProfile(withStatus(HttpStatus.valueOf(status)).body(TOKEN))

        assertFails()
    }

    @Test
    fun `설정이 비었거나 https 가 아닌 콜백 주소는 거부한다`() {
        assertThrows<IllegalArgumentException> { properties(clientSecret = " ") }
        assertThrows<IllegalArgumentException> { properties(redirectUri = "http://ieum.example.com/callback") }
        assertThrows<IllegalArgumentException> { properties(redirectUri = "/callback") }
    }

    private fun givenToken() {
        server.expect(requestTo(TOKEN_URI)).andRespond(json("""{"access_token":"$TOKEN"}"""))
    }

    private fun givenProfile(response: ResponseCreator) {
        server.expect(requestTo(PROFILE_URI)).andRespond(response)
    }

    private fun json(body: String) = withSuccess(body, MediaType.APPLICATION_JSON)

    /** 예외는 로그에 남으므로 시크릿과 원인 예외가 들어 있지 않은지도 확인한다. */
    private fun assertFails() {
        val exception = assertThrows<OAuthLoginException> { client.fetchUserProfile(CODE, "state") }

        assertThat(exception.reason).isEqualTo(Reason.FAILED)
        assertThat(exception.message).doesNotContain(SECRET, CODE, TOKEN)
        assertThat(exception).hasNoCause()
        server.verify()
    }

    private fun properties(
        clientSecret: String = SECRET,
        redirectUri: String = "http://localhost:8081/callback",
    ) = NaverOAuthProperties(
        clientId = "client-id",
        clientSecret = clientSecret,
        redirectUri = URI(redirectUri),
        authorizeUri = URI("https://nid.example.com/authorize"),
        tokenUri = URI(TOKEN_URI),
        profileUri = URI(PROFILE_URI),
    )

    private companion object {
        const val TOKEN_URI = "https://nid.example.com/token"
        const val PROFILE_URI = "https://openapi.example.com/me"
        const val SECRET = "test-secret-value"
        const val CODE = "test-code-value"
        const val TOKEN = "test-token-value"
    }
}
