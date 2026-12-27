package com.ieum.planning.config

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.net.URI

class WebPropertiesTest {
    @Test
    fun `로그인 후 이동할 주소에서 Origin 만 쓴다`() {
        val properties = WebProperties(URI("http://localhost:3000/login/callback"))

        assertThat(properties.frontendOrigin).isEqualTo("http://localhost:3000")
    }

    @ParameterizedTest
    @ValueSource(strings = ["http://ieum.example.com/login", "/login", "ftp://localhost/login"])
    fun `https 나 localhost 가 아닌 주소를 거부한다`(uri: String) {
        assertThrows<IllegalArgumentException> { WebProperties(URI(uri)) }
    }
}
