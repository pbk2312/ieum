package com.ieum.member.domain.auth

/** [message] 는 서버 로그용이다. 인가 코드, 토큰, 제공자의 응답 본문을 담지 않는다. */
class OAuthLoginException(
    val reason: Reason,
    override val message: String,
) : RuntimeException(message) {
    enum class Reason {
        CANCELLED,
        INVALID_STATE,
        FAILED,
    }
}
