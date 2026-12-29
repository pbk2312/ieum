package com.ieum.planning.adapter.input.web.auth

import org.springframework.security.oauth2.jwt.Jwt

/** member-service 는 Access Token 의 sub 에 회원 ID 를 넣는다. */
fun Jwt.memberId(): Long = requireNotNull(subject) { "Access Token 에 sub 가 없습니다." }.toLong()
