package com.ieum.member.adapter.input.web.auth

import com.ieum.member.application.port.input.OAuthLoginCommand
import com.ieum.member.application.port.input.OAuthLoginUseCase
import com.ieum.member.domain.auth.OAuthLoginException
import com.ieum.member.domain.auth.OAuthLoginException.Reason
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseCookie
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.CookieValue
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.util.UriComponentsBuilder
import java.net.URI

@Tag(name = "Auth", description = "로그인과 토큰")
@RestController
@RequestMapping("/api/auth/oauth2/naver")
class NaverLoginController(
    private val oauthLoginUseCase: OAuthLoginUseCase,
    private val cookies: AuthCookies,
    private val properties: AuthWebProperties,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Operation(summary = "네이버 로그인 시작", description = "브라우저를 이 주소로 이동시킨다. 네이버로 리다이렉트한다.")
    @GetMapping
    fun start(): ResponseEntity<Void> {
        val start = oauthLoginUseCase.start()
        return redirect(start.authorizationUri, cookies.state(start.state))
    }

    @Operation(
        summary = "네이버 로그인 콜백",
        description = "네이버가 호출한다. 결과와 관계없이 프론트엔드로 리다이렉트하고, 실패하면 error 파라미터를 붙인다.",
    )
    @GetMapping("/callback")
    fun callback(
        @RequestParam(required = false) code: String?,
        @RequestParam(required = false) state: String?,
        @RequestParam(required = false) error: String?,
        @CookieValue(AuthCookies.STATE, required = false) expectedState: String?,
    ): ResponseEntity<Void> =
        try {
            val token = oauthLoginUseCase.login(OAuthLoginCommand(expectedState, state, code, error))
            // URL 은 기록에 남으므로 Access Token 은 리다이렉트에 싣지 않고 재발급 응답으로만 준다 (ADR 0007)
            redirect(
                properties.loginRedirectUri,
                cookies.expiredState(),
                cookies.refreshToken(token.value, token.validity),
            )
        } catch (exception: OAuthLoginException) {
            log.warn("네이버 로그인 실패: {} {}", exception.reason, exception.message)
            redirectFailure(exception.reason)
        } catch (exception: Exception) {
            log.error("네이버 로그인 처리 중 예상하지 못한 오류가 발생했습니다.", exception)
            redirectFailure(Reason.FAILED)
        }

    private fun redirectFailure(reason: Reason): ResponseEntity<Void> {
        val error =
            when (reason) {
                Reason.CANCELLED -> "cancelled"
                Reason.INVALID_STATE -> "invalid_state"
                Reason.FAILED -> "login_failed"
            }
        val location =
            UriComponentsBuilder
                .fromUri(properties.loginRedirectUri)
                .queryParam("error", error)
                .build(true)
                .toUri()
        return redirect(location, cookies.expiredState())
    }

    private fun redirect(
        location: URI,
        vararg cookies: ResponseCookie,
    ): ResponseEntity<Void> =
        ResponseEntity
            .status(HttpStatus.FOUND)
            .location(location)
            .header(HttpHeaders.SET_COOKIE, *cookies.map(ResponseCookie::toString).toTypedArray())
            .build()
}
