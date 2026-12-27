package com.ieum.member.adapter.output.persistence.member

import com.ieum.member.application.port.output.MemberOAuthAccountRepository
import com.ieum.member.domain.member.DuplicateOAuthAccountException
import com.ieum.member.domain.member.MemberOAuthAccount
import com.ieum.member.domain.member.OAuthIdentity
import org.hibernate.exception.ConstraintViolationException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Repository

@Repository
class MemberOAuthAccountPersistenceAdapter(
    private val jpaRepository: MemberOAuthAccountJpaRepository,
) : MemberOAuthAccountRepository {
    override fun save(account: MemberOAuthAccount): MemberOAuthAccount =
        try {
            jpaRepository.saveAndFlush(MemberOAuthAccountJpaEntity.from(account)).toDomain()
        } catch (exception: DataIntegrityViolationException) {
            throw if (exception.isDuplicateIdentity()) DuplicateOAuthAccountException() else exception
        }

    override fun findByIdentity(identity: OAuthIdentity): MemberOAuthAccount? =
        jpaRepository.findByProviderAndProviderUserId(identity.provider, identity.providerUserId)?.toDomain()

    override fun deleteAllByMemberId(memberId: Long) = jpaRepository.deleteAllByMemberId(memberId)

    // MySQL 은 제약 이름 앞에 테이블 이름을 붙여 알려 준다
    private fun DataIntegrityViolationException.isDuplicateIdentity(): Boolean =
        (cause as? ConstraintViolationException)?.constraintName?.endsWith(IDENTITY_UNIQUE_KEY) == true

    private companion object {
        const val IDENTITY_UNIQUE_KEY = "uk_member_oauth_accounts_provider_user"
    }
}
