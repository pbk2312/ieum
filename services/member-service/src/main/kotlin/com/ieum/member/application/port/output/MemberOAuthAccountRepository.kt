package com.ieum.member.application.port.output

import com.ieum.member.domain.member.MemberOAuthAccount
import com.ieum.member.domain.member.OAuthIdentity

interface MemberOAuthAccountRepository {
    /** 이미 연결된 계정이면 `DuplicateOAuthAccountException` 을 던진다. */
    fun save(account: MemberOAuthAccount): MemberOAuthAccount

    fun findByIdentity(identity: OAuthIdentity): MemberOAuthAccount?

    fun deleteAllByMemberId(memberId: Long)
}
