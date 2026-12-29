package com.ieum.planning.config

import com.ieum.planning.newRsaKeyPair
import com.ieum.planning.toBase64
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class JwtPropertiesTest {
    @Test
    fun `공개키를 읽는다`() {
        val publicKey = newRsaKeyPair().public

        assertThat(JwtProperties(ISSUER, publicKey.encoded.toBase64()).rsaPublicKey).isEqualTo(publicKey)
    }

    @Test
    fun `비어 있거나 짧거나 형식이 틀린 키는 값을 노출하지 않고 거부한다`() {
        assertInvalid("비어", "")
        assertInvalid("Base64", "-----BEGIN-----")
        assertInvalid("DER", "secret".toByteArray().toBase64())
        assertInvalid("2048비트", newRsaKeyPair(bits = 1024).public.encoded.toBase64())
    }

    @Test
    fun `발급자가 비어 있으면 거부한다`() {
        val publicKey = newRsaKeyPair().public.encoded.toBase64()

        assertThrows<IllegalArgumentException> { JwtProperties(" ", publicKey) }
    }

    private fun assertInvalid(
        reason: String,
        publicKey: String,
    ) {
        val exception = assertThrows<IllegalArgumentException> { JwtProperties(ISSUER, publicKey) }
        assertThat(exception).hasMessageContaining(reason).hasNoCause()
        if (publicKey.isNotEmpty()) assertThat(exception).hasMessageNotContaining(publicKey)
    }

    private companion object {
        const val ISSUER = "ieum-member-service"
    }
}
