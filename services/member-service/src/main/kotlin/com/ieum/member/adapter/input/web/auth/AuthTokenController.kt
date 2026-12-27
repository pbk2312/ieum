package com.ieum.member.adapter.input.web.auth

import com.ieum.member.adapter.input.web.common.ApiResponse
import com.ieum.member.application.port.input.LogoutUseCase
import com.ieum.member.application.port.input.RefreshTokenUseCase
import com.ieum.member.domain.auth.InvalidRefreshTokenException
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.CookieValue
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Auth", description = "로그인과 토큰")
@RestController
@RequestMapping("/api/auth")
class AuthTokenController(
    private val refreshTokenUseCase: RefreshTokenUseCase,
    private val logoutUseCase: LogoutUseCase,
    private val cookies: AuthCookies,
) {
    @Operation(
        summary = "Access Token 재발급",
        description = "Refresh Token 쿠키도 새 값으로 바뀐다. 같은 쿠키로 두 번 요청하면 로그인이 해제된다.",
    )
    @PostMapping("/refresh")
    fun refresh(
        @CookieValue(AuthCookies.REFRESH_TOKEN, required = false) refreshToken: String?,
    ): ResponseEntity<ApiResponse<AccessTokenResponse>> {
        val tokens = refreshTokenUseCase.refresh(refreshToken)
        val cookie = cookies.refreshToken(tokens.refreshToken.value, tokens.refreshToken.validity)
        return ResponseEntity
            .ok()
            .header(HttpHeaders.SET_COOKIE, cookie.toString())
            .body(ApiResponse.success(AccessTokenResponse.from(tokens.accessToken)))
    }

    @Operation(summary = "로그아웃", description = "이 로그인에서 발급된 Refresh Token 을 모두 폐기한다.")
    @PostMapping("/logout")
    fun logout(
        @CookieValue(AuthCookies.REFRESH_TOKEN, required = false) refreshToken: String?,
    ): ResponseEntity<Void> {
        logoutUseCase.logout(refreshToken)
        return ResponseEntity
            .noContent()
            .header(HttpHeaders.SET_COOKIE, cookies.expiredRefreshToken().toString())
            .build()
    }

    @ExceptionHandler(InvalidRefreshTokenException::class)
    fun handleInvalidRefreshToken(exception: InvalidRefreshTokenException): ResponseEntity<ApiResponse<Nothing>> =
        ResponseEntity
            .status(HttpStatus.UNAUTHORIZED)
            .header(HttpHeaders.SET_COOKIE, cookies.expiredRefreshToken().toString())
            .body(ApiResponse.failure(HttpStatus.UNAUTHORIZED.name, exception.message))
}
