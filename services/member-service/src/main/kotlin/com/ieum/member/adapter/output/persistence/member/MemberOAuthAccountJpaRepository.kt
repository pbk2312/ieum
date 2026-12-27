package com.ieum.member.adapter.output.persistence.member

import com.ieum.member.domain.member.OAuthProvider
import org.springframework.data.jpa.repository.JpaRepository

interface MemberOAuthAccountJpaRepository : JpaRepository<MemberOAuthAccountJpaEntity, Long> {
    fun findByProviderAndProviderUserId(
        provider: OAuthProvider,
        providerUserId: String,
    ): MemberOAuthAccountJpaEntity?

    fun deleteAllByMemberId(memberId: Long)
}
