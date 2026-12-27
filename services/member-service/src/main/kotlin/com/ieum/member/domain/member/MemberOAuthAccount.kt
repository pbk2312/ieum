package com.ieum.member.domain.member

import java.time.Instant

/** 회원의 로그인 수단. 회원 한 명이 여러 개를 가질 수 있다. */
class MemberOAuthAccount(
    val id: Long?,
    val memberId: Long,
    val identity: OAuthIdentity,
    val createdAt: Instant,
)
