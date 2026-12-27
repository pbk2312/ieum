package com.ieum.planning.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.net.URI

@ConfigurationProperties("ieum.auth.web")
class WebProperties(
    loginRedirectUri: URI,
) {
    /** 브라우저에서 API 를 호출할 수 있는 유일한 Origin. */
    val frontendOrigin: String = "${loginRedirectUri.scheme}://${loginRedirectUri.authority}"

    init {
        val isLoopback = loginRedirectUri.host in setOf("localhost", "127.0.0.1")
        require(
            loginRedirectUri.host != null &&
                (loginRedirectUri.scheme == "https" || (loginRedirectUri.scheme == "http" && isLoopback)),
        ) { "LOGIN_REDIRECT_URI 는 https URL 이어야 합니다. http 는 localhost 에서만 쓸 수 있습니다." }
    }
}
