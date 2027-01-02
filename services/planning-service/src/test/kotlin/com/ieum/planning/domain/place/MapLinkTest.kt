package com.ieum.planning.domain.place

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class MapLinkTest {
    @ParameterizedTest
    @ValueSource(
        strings = [
            "https://naver.me/abc123",
            "https://map.naver.com/p/entry/place/11555552?c=15.00,0,0,0,dh",
            "https://m.map.naver.com/appLink.naver?pinId=11555552&menu=location",
            "https://m.place.naver.com/place/11555552/home",
            "https://MAP.NAVER.COM/p/search/%EC%84%B1%EC%88%98",
        ],
    )
    fun `네이버 지도의 주소를 받는다`(url: String) {
        assertThat(MapLink.of(" $url ").value).isEqualTo(url)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "",
            "대림창고",
            "naver.me/abc123",
            "//naver.me/abc123",
            "http://naver.me/abc123",
            "javascript:alert(1)//naver.me",
            "https://naver.com/",
            "https://naver.me.evil.com/abc123",
            "https://evilnaver.me/abc123",
            "https://naver.me@evil.com/abc123",
            "https://user@naver.me/abc123",
            "https://naver.me:8443/abc123",
            "https://evil.com\\@naver.me/abc123",
            "https://evil.com/https://naver.me/abc123",
            "https://naver.me/abc 123",
            "https://naver.me/abc\n123",
            "https://naver.me/대림창고",
        ],
    )
    fun `다른 주소는 거부한다`(url: String) {
        assertInvalid(url)
    }

    @Test
    fun `500자까지 받는다`() {
        val prefix = "https://naver.me/"

        MapLink.of(prefix + "a".repeat(500 - prefix.length))
        assertInvalid(prefix + "a".repeat(501 - prefix.length))
    }

    private fun assertInvalid(url: String) {
        assertThat(assertThrows<BusinessException> { MapLink.of(url) }.errorCode).isEqualTo(ErrorCode.INVALID_INPUT)
    }
}
