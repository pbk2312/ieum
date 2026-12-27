package com.ieum.member.adapter.output.persistence.member

import com.ieum.member.domain.member.MemberOAuthAccount
import com.ieum.member.domain.member.OAuthIdentity
import com.ieum.member.domain.member.OAuthProvider
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant

@Entity
@Table(name = "member_oauth_accounts")
class MemberOAuthAccountJpaEntity(
    @Column(nullable = false, updatable = false)
    val memberId: Long,
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, updatable = false, length = 20)
    val provider: OAuthProvider,
    @Column(nullable = false, updatable = false)
    val providerUserId: String,
    @Column(nullable = false, updatable = false)
    val createdAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    fun toDomain(): MemberOAuthAccount =
        MemberOAuthAccount(
            id = id,
            memberId = memberId,
            identity = OAuthIdentity(provider, providerUserId),
            createdAt = createdAt,
        )

    companion object {
        fun from(account: MemberOAuthAccount): MemberOAuthAccountJpaEntity =
            MemberOAuthAccountJpaEntity(
                memberId = account.memberId,
                provider = account.identity.provider,
                providerUserId = account.identity.providerUserId,
                createdAt = account.createdAt,
            )
    }
}
