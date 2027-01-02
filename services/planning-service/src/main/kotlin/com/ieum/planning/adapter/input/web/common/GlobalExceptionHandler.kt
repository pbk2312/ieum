package com.ieum.planning.adapter.input.web.common

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.WebRequest
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler

@RestControllerAdvice
class GlobalExceptionHandler : ResponseEntityExceptionHandler() {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(BusinessException::class)
    fun handleBusinessException(exception: BusinessException): ResponseEntity<ApiResponse<Nothing>> =
        ResponseEntity
            .status(exception.errorCode.toHttpStatus())
            .body(ApiResponse.failure(exception.errorCode.name, exception.message))

    @ExceptionHandler(Exception::class)
    fun handleUnexpectedException(exception: Exception): ResponseEntity<ApiResponse<Nothing>> {
        log.error("처리하지 못한 예외가 발생했습니다.", exception)
        val status = HttpStatus.INTERNAL_SERVER_ERROR
        return ResponseEntity.status(status).body(ApiResponse.failure(status.name, messageOf(status)))
    }

    override fun handleMethodArgumentNotValid(
        ex: MethodArgumentNotValidException,
        headers: HttpHeaders,
        status: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? {
        val message = ex.bindingResult.fieldErrors.joinToString(", ") { "${it.field}: ${it.defaultMessage}" }
        val body = ApiResponse.failure(codeOf(status), message.ifEmpty { messageOf(status) })
        return super.handleExceptionInternal(ex, body, headers, status, request)
    }

    // Spring MVC 표준 예외의 ProblemDetail 본문을 공통 응답으로 바꾸는 단일 지점이다
    override fun handleExceptionInternal(
        ex: Exception,
        body: Any?,
        headers: HttpHeaders,
        statusCode: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? {
        if (statusCode.is5xxServerError) {
            log.error("요청 처리 중 서버 오류가 발생했습니다.", ex)
        }
        val response = ApiResponse.failure(codeOf(statusCode), messageOf(statusCode))
        return super.handleExceptionInternal(ex, response, headers, statusCode, request)
    }

    private fun ErrorCode.toHttpStatus(): HttpStatus =
        when (this) {
            ErrorCode.INVALID_INPUT -> HttpStatus.BAD_REQUEST
            ErrorCode.FORBIDDEN -> HttpStatus.FORBIDDEN
            ErrorCode.NOT_FOUND -> HttpStatus.NOT_FOUND
            ErrorCode.CONFLICT -> HttpStatus.CONFLICT
        }

    private fun codeOf(status: HttpStatusCode): String =
        HttpStatus.resolve(status.value())?.name ?: "HTTP_${status.value()}"

    private fun messageOf(status: HttpStatusCode): String =
        when {
            status.is5xxServerError -> "서버에서 요청을 처리하지 못했습니다."
            status.value() == HttpStatus.NOT_FOUND.value() -> "요청한 경로를 찾을 수 없습니다."
            status.value() == HttpStatus.METHOD_NOT_ALLOWED.value() -> "지원하지 않는 HTTP 메서드입니다."
            else -> "요청 형식이 올바르지 않습니다."
        }
}
