package com.ieum.planning.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.security.KeyFactory
import java.security.interfaces.RSAPublicKey
import java.security.spec.InvalidKeySpecException
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/** 키는 DER 를 한 줄 Base64 로 쓴 값이다. 서명은 member-service 만 하므로 개인키를 받지 않는다. */
@ConfigurationProperties("ieum.auth.jwt")
class JwtProperties(
    val issuer: String,
    publicKey: String,
) {
    val rsaPublicKey: RSAPublicKey = parse(publicKey)

    init {
        require(issuer.isNotBlank()) { "JWT 발급자가 비어 있습니다." }
        require(rsaPublicKey.modulus.bitLength() >= MIN_KEY_BITS) { "JWT 키는 ${MIN_KEY_BITS}비트 이상이어야 합니다." }
    }

    private fun parse(value: String): RSAPublicKey {
        require(value.isNotBlank()) { "JWT_PUBLIC_KEY 값이 비어 있습니다." }
        return try {
            val spec = X509EncodedKeySpec(Base64.getDecoder().decode(value))
            KeyFactory.getInstance("RSA").generatePublic(spec) as RSAPublicKey
        } catch (_: IllegalArgumentException) {
            throw IllegalArgumentException("JWT_PUBLIC_KEY 값은 한 줄 Base64 여야 합니다.")
        } catch (_: InvalidKeySpecException) {
            throw IllegalArgumentException("JWT_PUBLIC_KEY 값은 RSA 키의 DER 형식이어야 합니다.")
        }
    }

    private companion object {
        const val MIN_KEY_BITS = 2048
    }
}
