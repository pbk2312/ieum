package com.ieum.member.domain.member

import com.ieum.member.domain.exception.BusinessException
import com.ieum.member.domain.exception.ErrorCode

/** 외부 계정의 동일성을 정한다. 같은 값은 서비스 전체에서 한 회원에게만 연결된다. */
data class OAuthIdentity(
    val provider: OAuthProvider,
    val providerUserId: String,
) {
    init {
        if (providerUserId.isBlank() || providerUserId.length > MAX_PROVIDER_USER_ID_LENGTH) {
            throw BusinessException(
                ErrorCode.INVALID_INPUT,
                "제공자 사용자 ID 는 1자 이상 ${MAX_PROVIDER_USER_ID_LENGTH}자 이하여야 합니다.",
            )
        }
    }

    private companion object {
        const val MAX_PROVIDER_USER_ID_LENGTH = 255
    }
}
