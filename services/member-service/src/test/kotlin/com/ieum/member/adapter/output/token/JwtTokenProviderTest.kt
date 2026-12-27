package com.ieum.member.adapter.output.token

import com.ieum.member.config.SecurityConfig
import com.ieum.member.newRsaKeyPair
import com.ieum.member.toBase64
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.security.oauth2.jwt.JwtException
import java.security.KeyPair
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class JwtTokenProviderTest {
    private val config = SecurityConfig()
    private val keyPair = newRsaKeyPair()
    private val properties = properties(keyPair)

    @Test
    fun `sub 에 회원 ID 를 담고 15분 뒤 만료되는 RS256 토큰을 발급한다`() {
        val token = provider().issueAccessToken(42)

        val jwt = config.jwtDecoder(properties).decode(token.value)
        assertThat(jwt.subject).isEqualTo("42")
        assertThat(jwt.getClaimAsString("iss")).isEqualTo(ISSUER)
        assertThat(jwt.headers["alg"]).isEqualTo("RS256")
        assertThat(jwt.id).isNotBlank()
        assertThat(Duration.between(jwt.issuedAt, jwt.expiresAt)).isEqualTo(Duration.ofMinutes(15))
        assertThat(token.validity).isEqualTo(Duration.ofMinutes(15))
    }

    @Test
    fun `다른 키로 서명한 토큰을 거부한다`() {
        val forged = provider(properties(newRsaKeyPair())).issueAccessToken(42)

        assertRejected(forged.value)
    }

    @Test
    fun `만료된 토큰을 거부한다`() {
        val expired = provider(issuedAt = Instant.now().minus(Duration.ofMinutes(17))).issueAccessToken(42)

        assertRejected(expired.value)
    }

    @Test
    fun `다른 발급자의 토큰을 거부한다`() {
        val other = provider(properties(keyPair, issuer = "other")).issueAccessToken(42)

        assertRejected(other.value)
    }

    @Test
    fun `짝이 맞지 않거나 짧거나 형식이 틀린 키는 값을 노출하지 않고 거부한다`() {
        val private = keyPair.private.encoded.toBase64()
        val public = keyPair.public.encoded.toBase64()

        assertInvalid("짝이 맞지") { JwtProperties(ISSUER, private, newRsaKeyPair().public.encoded.toBase64()) }
        assertInvalid("2048비트") { properties(newRsaKeyPair(bits = 1024)) }
        assertInvalid("비어") { JwtProperties(ISSUER, "", public) }
        assertInvalid("Base64") { JwtProperties(ISSUER, "-----BEGIN-----", public) }
        assertInvalid("DER") { JwtProperties(ISSUER, "secret".toByteArray().toBase64(), public) }
    }

    private fun assertRejected(token: String) {
        assertThrows<JwtException> { config.jwtDecoder(properties).decode(token) }
    }

    private fun assertInvalid(
        reason: String,
        block: () -> Unit,
    ) {
        assertThat(assertThrows<IllegalArgumentException> { block() })
            .hasMessageContaining(reason)
            .hasNoCause()
    }

    private fun provider(
        properties: JwtProperties = this.properties,
        issuedAt: Instant = Instant.now(),
    ) = JwtTokenProvider(config.jwtEncoder(properties), properties, Clock.fixed(issuedAt, ZoneOffset.UTC))

    private fun properties(
        keyPair: KeyPair,
        issuer: String = ISSUER,
    ) = JwtProperties(issuer, keyPair.private.encoded.toBase64(), keyPair.public.encoded.toBase64())

    private companion object {
        const val ISSUER = "ieum-member-service"
    }
}
