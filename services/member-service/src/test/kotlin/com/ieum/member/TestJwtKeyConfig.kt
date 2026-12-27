package com.ieum.member

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.test.context.DynamicPropertyRegistrar
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.util.Base64

/** 컴포넌트 스캔으로 모든 통합 테스트에 적용된다. */
@Configuration(proxyBeanMethods = false)
class TestJwtKeyConfig {
    @Bean
    fun jwtKeyProperties(): DynamicPropertyRegistrar =
        DynamicPropertyRegistrar { registry ->
            val keyPair = newRsaKeyPair()
            registry.add("JWT_PRIVATE_KEY") { keyPair.private.encoded.toBase64() }
            registry.add("JWT_PUBLIC_KEY") { keyPair.public.encoded.toBase64() }
        }
}

fun newRsaKeyPair(bits: Int = 2048): KeyPair =
    KeyPairGenerator.getInstance("RSA").apply { initialize(bits) }.generateKeyPair()

fun ByteArray.toBase64(): String = Base64.getEncoder().encodeToString(this)
