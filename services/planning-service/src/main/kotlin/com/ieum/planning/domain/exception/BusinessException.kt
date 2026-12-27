package com.ieum.planning.domain.exception

/** [message] 는 API 응답에 그대로 나가므로 내부 정보를 담지 않는다. */
open class BusinessException(
    val errorCode: ErrorCode,
    override val message: String,
) : RuntimeException(message)
