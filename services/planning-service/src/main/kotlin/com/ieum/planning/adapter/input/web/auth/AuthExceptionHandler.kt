package com.ieum.planning.adapter.input.web.auth

import com.ieum.planning.adapter.input.web.common.ApiResponse
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.AuthenticationException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/** 모든 예외를 500 으로 바꾸는 공통 처리기보다 먼저 실행돼야 한다. */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
class AuthExceptionHandler {
    @ExceptionHandler(AuthenticationException::class)
    fun handleAuthentication(): ResponseEntity<ApiResponse<Nothing>> =
        ResponseEntity
            .status(HttpStatus.UNAUTHORIZED)
            .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
            .body(ApiResponse.failure(HttpStatus.UNAUTHORIZED.name, "로그인이 필요합니다."))
}
