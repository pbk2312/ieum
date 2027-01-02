package com.ieum.planning.domain.place

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import java.net.URI
import java.net.URISyntaxException

/** 네이버 지도의 주소. 다른 회원이 누르는 링크라서 정해진 호스트만 받는다. */
data class MapLink(
    val value: String,
) {
    companion object {
        const val MAX_LENGTH = 500

        // 뒤의 두 호스트는 휴대폰 브라우저에서 지도를 열면 이동하는 곳이다
        private val HOSTS = setOf("naver.me", "map.naver.com", "m.map.naver.com", "m.place.naver.com")

        fun of(url: String): MapLink {
            val trimmed = url.trim()
            if (trimmed.length > MAX_LENGTH || !isNaverMap(trimmed)) {
                throw BusinessException(ErrorCode.INVALID_INPUT, "네이버 지도에서 복사한 링크를 입력하세요.")
            }
            return MapLink(trimmed)
        }

        private fun isNaverMap(url: String): Boolean {
            // URI 는 ASCII 가 아닌 글자를 허용하지만 브라우저의 해석과 다를 수 있다
            if (url.any { it.code !in 0x21..0x7E }) return false
            val uri =
                try {
                    URI(url)
                } catch (_: URISyntaxException) {
                    return false
                }
            return uri.scheme.equals("https", ignoreCase = true) &&
                uri.rawAuthority?.lowercase() in HOSTS
        }
    }
}
