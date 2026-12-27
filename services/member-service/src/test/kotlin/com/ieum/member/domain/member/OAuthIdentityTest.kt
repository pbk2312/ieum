package com.ieum.member.domain.member

import com.ieum.member.domain.exception.BusinessException
import com.ieum.member.domain.exception.ErrorCode
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class OAuthIdentityTest {
    @Test
    fun `제공자와 제공자 사용자 ID 가 같으면 같은 계정이다`() {
        assertThat(OAuthIdentity(OAuthProvider.NAVER, "user-1"))
            .isEqualTo(OAuthIdentity(OAuthProvider.NAVER, "user-1"))
    }

    @Test
    fun `제공자 사용자 ID 는 대소문자를 구분한다`() {
        assertThat(OAuthIdentity(OAuthProvider.NAVER, "Abc"))
            .isNotEqualTo(OAuthIdentity(OAuthProvider.NAVER, "abc"))
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "   "])
    fun `빈 제공자 사용자 ID 는 거부한다`(providerUserId: String) {
        assertInvalidInput(providerUserId)
    }

    @Test
    fun `제공자 사용자 ID 는 255자까지 허용한다`() {
        assertThat(OAuthIdentity(OAuthProvider.NAVER, "a".repeat(255)).providerUserId).hasSize(255)
        assertInvalidInput("a".repeat(256))
    }

    private fun assertInvalidInput(providerUserId: String) {
        val exception = assertThrows<BusinessException> { OAuthIdentity(OAuthProvider.NAVER, providerUserId) }
        assertThat(exception.errorCode).isEqualTo(ErrorCode.INVALID_INPUT)
    }
}
