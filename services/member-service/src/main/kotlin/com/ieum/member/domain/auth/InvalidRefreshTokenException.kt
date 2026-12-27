package com.ieum.member.domain.auth

/** 만료, 폐기, 재사용을 구분해 알려 주지 않는다. */
class InvalidRefreshTokenException : RuntimeException() {
    override val message: String = "로그인이 만료되었습니다. 다시 로그인해 주세요."
}
