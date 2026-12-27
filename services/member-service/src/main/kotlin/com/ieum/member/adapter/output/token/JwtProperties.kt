package com.ieum.member.adapter.output.token

import org.springframework.boot.context.properties.ConfigurationProperties
import java.security.KeyFactory
import java.security.interfaces.RSAPrivateCrtKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.InvalidKeySpecException
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/** 키는 DER 를 한 줄 Base64 로 쓴 값이다. 오류 메시지에 키 값을 담지 않는다. */
@ConfigurationProperties("ieum.auth.jwt")
class JwtProperties(
    val issuer: String,
    privateKey: String,
    publicKey: String,
) {
    val rsaPrivateKey: RSAPrivateCrtKey =
        parse("JWT_PRIVATE_KEY", privateKey) { generatePrivate(PKCS8EncodedKeySpec(it)) as RSAPrivateCrtKey }
    val rsaPublicKey: RSAPublicKey =
        parse("JWT_PUBLIC_KEY", publicKey) { generatePublic(X509EncodedKeySpec(it)) as RSAPublicKey }

    init {
        require(issuer.isNotBlank()) { "JWT 발급자가 비어 있습니다." }
        require(rsaPublicKey.modulus.bitLength() >= MIN_KEY_BITS) { "JWT 키는 ${MIN_KEY_BITS}비트 이상이어야 합니다." }
        require(
            rsaPrivateKey.modulus == rsaPublicKey.modulus &&
                rsaPrivateKey.publicExponent == rsaPublicKey.publicExponent,
        ) { "JWT_PRIVATE_KEY 와 JWT_PUBLIC_KEY 의 짝이 맞지 않습니다." }
    }

    private fun <T> parse(
        name: String,
        value: String,
        generate: KeyFactory.(ByteArray) -> T,
    ): T {
        require(value.isNotBlank()) { "$name 값이 비어 있습니다." }
        return try {
            KeyFactory.getInstance("RSA").generate(Base64.getDecoder().decode(value))
        } catch (_: IllegalArgumentException) {
            throw IllegalArgumentException("$name 값은 한 줄 Base64 여야 합니다.")
        } catch (_: InvalidKeySpecException) {
            throw IllegalArgumentException("$name 값은 RSA 키의 DER 형식이어야 합니다.")
        }
    }

    private companion object {
        const val MIN_KEY_BITS = 2048
    }
}
