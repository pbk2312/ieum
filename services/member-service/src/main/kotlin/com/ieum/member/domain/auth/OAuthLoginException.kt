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

    companion object {
        private const val MAX_CODE_LENGTH = 40
        private val UNSAFE = Regex("[^A-Za-z0-9_-]")

        /** 제공자나 요청자가 보낸 오류 코드는 로그 줄을 위조할 수 없게 다듬어 남긴다. */
        fun errorCode(value: String): String = "error=" + value.take(MAX_CODE_LENGTH).replace(UNSAFE, "?")
    }
}
