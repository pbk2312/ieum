package com.ieum.planning

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import org.springframework.test.context.DynamicPropertyRegistrar
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.time.Duration
import java.time.Instant
import java.util.Base64

private val testKeyPair: KeyPair = newRsaKeyPair()

/** 컴포넌트 스캔으로 모든 통합 테스트에 적용된다. */
@Configuration(proxyBeanMethods = false)
class TestJwtKeyConfig {
    @Bean
    fun jwtKeyProperties(): DynamicPropertyRegistrar =
        DynamicPropertyRegistrar { registry ->
            registry.add("JWT_PUBLIC_KEY") { testKeyPair.public.encoded.toBase64() }
        }
}

/** member-service 가 발급하는 Access Token 과 같은 형식의 토큰. */
fun accessToken(
    memberId: Long = 42,
    keyPair: KeyPair = testKeyPair,
    issuer: String = "ieum-member-service",
    issuedAt: Instant = Instant.now(),
): String {
    val claims =
        JwtClaimsSet
            .builder()
            .issuer(issuer)
            .subject(memberId.toString())
            .issuedAt(issuedAt)
            .expiresAt(issuedAt.plus(Duration.ofMinutes(15)))
            .build()
    val encoder =
        NimbusJwtEncoder.withKeyPair(keyPair.public as RSAPublicKey, keyPair.private as RSAPrivateKey).build()
    val header = JwsHeader.with(SignatureAlgorithm.RS256).build()
    return encoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue
}

fun newRsaKeyPair(bits: Int = 2048): KeyPair =
    KeyPairGenerator.getInstance("RSA").apply { initialize(bits) }.generateKeyPair()

fun ByteArray.toBase64(): String = Base64.getEncoder().encodeToString(this)
