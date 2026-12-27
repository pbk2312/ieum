package com.ieum.member.application.port.input

interface LogoutUseCase {
    /** 토큰이 없거나 이미 쓸 수 없어도 실패하지 않는다. */
    fun logout(refreshToken: String?)
}
