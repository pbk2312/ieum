package com.ieum.member.adapter.output.external.naver

import com.fasterxml.jackson.annotation.JsonProperty

/** 네이버는 실패해도 HTTP 200 과 [error] 를 보낼 수 있다. 토큰이 로그에 남지 않도록 data class 로 만들지 않는다. */
class NaverTokenResponse(
    @JsonProperty("access_token") val accessToken: String?,
    @JsonProperty("error") val error: String?,
)

class NaverUserInfoResponse(
    @JsonProperty("resultcode") val resultCode: String?,
    @JsonProperty("response") val userInfo: NaverUserInfo?,
)

/** [id] 는 네이버 애플리케이션마다 다르게 발급되는 고유 식별자다. */
class NaverUserInfo(
    @JsonProperty("id") val id: String?,
    @JsonProperty("nickname") val nickname: String?,
    @JsonProperty("profile_image") val profileImage: String?,
)
