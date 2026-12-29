package com.ieum.planning.domain.exception

/** 비즈니스 규칙 위반의 종류. HTTP 상태는 웹 어댑터가 결정한다. */
enum class ErrorCode {
    INVALID_INPUT,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT,
}
