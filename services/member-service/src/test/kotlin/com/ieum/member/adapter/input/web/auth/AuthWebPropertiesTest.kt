package com.ieum.member.adapter.input.web.auth

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.net.URI

class AuthWebPropertiesTest {
    @Test
    fun `이동할 주소에서 허용할 Origin 을 얻는다`() {
        val properties = AuthWebProperties(URI("http://localhost:3000/login/callback"), cookieSecure = false)

        assertThat(properties.frontendOrigin).isEqualTo("http://localhost:3000")
    }

    @ParameterizedTest
    @ValueSource(strings = ["/login", "http://ieum.example.com", "javascript:alert(1)"])
    fun `안전하지 않은 주소는 거부한다`(uri: String) {
        assertThrows<IllegalArgumentException> { AuthWebProperties(URI(uri), cookieSecure = true) }
    }
}
