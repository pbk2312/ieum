package com.ieum.member.adapter.output.external.naver

import org.springframework.boot.context.properties.ConfigurationProperties
import java.net.URI

/** 로그에 Client Secret 이 남지 않도록 data class 로 만들지 않는다. */
@ConfigurationProperties("ieum.auth.naver")
class NaverOAuthProperties(
    val clientId: String,
    val clientSecret: String,
    val redirectUri: URI,
    val authorizeUri: URI,
    val tokenUri: URI,
    val profileUri: URI,
) {
    init {
        require(clientId.isNotBlank()) { "NAVER_CLIENT_ID 가 비어 있습니다." }
        require(clientSecret.isNotBlank()) { "NAVER_CLIENT_SECRET 이 비어 있습니다." }
        require(
            redirectUri.host != null &&
                (redirectUri.scheme == "https" || (redirectUri.scheme == "http" && isLoopback())),
        ) { "NAVER_REDIRECT_URI 는 https URL 이어야 합니다. http 는 localhost 에서만 쓸 수 있습니다." }
    }

    private fun isLoopback() = redirectUri.host in setOf("localhost", "127.0.0.1")
}
