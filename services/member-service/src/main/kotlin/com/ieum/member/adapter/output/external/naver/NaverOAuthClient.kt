package com.ieum.member.adapter.output.external.naver

import com.ieum.member.application.port.output.OAuthClient
import com.ieum.member.application.port.output.OAuthUserProfile
import com.ieum.member.domain.auth.OAuthLoginException
import com.ieum.member.domain.exception.BusinessException
import com.ieum.member.domain.member.OAuthIdentity
import com.ieum.member.domain.member.OAuthProvider
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.client.body
import org.springframework.web.util.UriComponentsBuilder
import java.net.URI

@Component
class NaverOAuthClient(
    builder: RestClient.Builder,
    private val properties: NaverOAuthProperties,
) : OAuthClient {
    private val restClient = builder.build()

    override fun authorizationUri(state: String): URI =
        UriComponentsBuilder
            .fromUri(properties.authorizeUri)
            .queryParam("response_type", "code")
            .queryParam("client_id", "{clientId}")
            .queryParam("redirect_uri", "{redirectUri}")
            .queryParam("state", "{state}")
            .encode()
            .buildAndExpand(properties.clientId, properties.redirectUri, state)
            .toUri()

    override fun fetchUserProfile(
        code: String,
        state: String,
    ): OAuthUserProfile = fetchUserInfo(requestAccessToken(code, state)).toProfile()

    private fun requestAccessToken(
        code: String,
        state: String,
    ): String {
        // 주소는 프록시와 접근 로그에 남으므로 Client Secret 은 본문으로 보낸다
        val form =
            LinkedMultiValueMap<String, String>().apply {
                add("grant_type", "authorization_code")
                add("client_id", properties.clientId)
                add("client_secret", properties.clientSecret)
                add("redirect_uri", properties.redirectUri.toString())
                add("code", code)
                add("state", state)
            }
        val response =
            call("토큰 발급") {
                restClient
                    .post()
                    .uri(properties.tokenUri)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body<NaverTokenResponse>()
            }
        response?.error?.let { throw failure("네이버가 토큰 발급을 거부했습니다. ${OAuthLoginException.errorCode(it)}") }
        return response?.accessToken?.takeIf(String::isNotBlank) ?: throw failure("네이버 토큰 응답이 비어 있습니다.")
    }

    private fun fetchUserInfo(accessToken: String): NaverUserInfo {
        val response =
            call("사용자 정보 조회") {
                restClient
                    .get()
                    .uri(properties.profileUri)
                    .headers { it.setBearerAuth(accessToken) }
                    .retrieve()
                    .body<NaverUserInfoResponse>()
            }
        if (response?.resultCode != SUCCESS) throw failure("네이버가 사용자 정보 조회를 거부했습니다.")
        return response.userInfo ?: throw failure("네이버 사용자 정보가 비어 있습니다.")
    }

    private fun NaverUserInfo.toProfile(): OAuthUserProfile =
        try {
            OAuthUserProfile(OAuthIdentity(OAuthProvider.NAVER, id.orEmpty()), nickname, profileImage)
        } catch (_: BusinessException) {
            throw failure("네이버 사용자 ID 가 올바르지 않습니다.")
        }

    /** 원래 예외의 메시지에는 응답 본문이 들어 있을 수 있어 상태 코드와 예외 종류만 남긴다. */
    private fun <T> call(
        action: String,
        request: () -> T,
    ): T =
        try {
            request()
        } catch (exception: RestClientResponseException) {
            throw failure("네이버 $action 실패: HTTP ${exception.statusCode.value()}")
        } catch (exception: RestClientException) {
            throw failure("네이버 $action 실패: ${exception.javaClass.simpleName}")
        }

    private fun failure(message: String) = OAuthLoginException(OAuthLoginException.Reason.FAILED, message)

    private companion object {
        const val SUCCESS = "00"
    }
}
