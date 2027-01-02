package com.ieum.member.adapter.output.persistence.member

import com.ieum.member.application.port.output.MemberOAuthAccountRepository
import com.ieum.member.application.port.output.MemberRepository
import com.ieum.member.domain.exception.BusinessException
import com.ieum.member.domain.exception.ErrorCode
import com.ieum.member.domain.member.DuplicateOAuthAccountException
import com.ieum.member.domain.member.Member
import com.ieum.member.domain.member.MemberOAuthAccount
import com.ieum.member.domain.member.MemberStatus
import com.ieum.member.domain.member.OAuthIdentity
import com.ieum.member.domain.member.OAuthProvider
import com.ieum.member.fixture.MemberFixture
import com.ieum.member.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate
import java.time.Instant
import java.util.UUID

/** 1차 캐시가 아니라 DB 의 값을 확인하도록 테스트 전체를 한 트랜잭션으로 묶지 않는다. */
@IntegrationTest
class MemberPersistenceTest(
    @Autowired private val members: MemberRepository,
    @Autowired private val accounts: MemberOAuthAccountRepository,
    @Autowired private val transactionManager: PlatformTransactionManager,
) {
    @Test
    fun `회원을 저장하고 조회하면 모든 값이 유지된다`() {
        val saved = members.save(Member.create("이음🙂", "https://example.com/a.png", NOW))

        val found = find(saved.requiredId())

        assertThat(found.nickname).isEqualTo("이음🙂")
        assertThat(found.profileImage).isEqualTo("https://example.com/a.png")
        assertThat(found.status).isEqualTo(MemberStatus.ACTIVE)
        assertThat(found.createdAt).isEqualTo(NOW)
        assertThat(found.updatedAt).isEqualTo(NOW)
    }

    @Test
    fun `없는 회원과 OAuth 계정은 null 이다`() {
        assertThat(members.findById(-1)).isNull()
        assertThat(accounts.findByIdentity(newIdentity())).isNull()
    }

    @Test
    fun `변경한 회원 상태를 저장한다`() {
        val member = saveMember()
        member.withdraw(LATER)

        members.save(member)

        val found = find(member.requiredId())
        assertThat(found.status).isEqualTo(MemberStatus.WITHDRAWN)
        assertThat(found.nickname).isEqualTo("탈퇴한 회원")
        assertThat(found.profileImage).isNull()
        assertThat(found.createdAt).isEqualTo(NOW)
        assertThat(found.updatedAt).isEqualTo(LATER)
    }

    @Test
    fun `OAuth 계정을 저장하고 조회한다`() {
        val memberId = saveMember().requiredId()
        val identity = newIdentity()

        val saved = accounts.save(account(memberId, identity))

        val found = requireNotNull(accounts.findByIdentity(identity))
        assertThat(found.id).isNotNull().isEqualTo(saved.id)
        assertThat(found.memberId).isEqualTo(memberId)
        assertThat(found.identity).isEqualTo(identity)
        assertThat(found.createdAt).isEqualTo(NOW)
    }

    @Test
    fun `같은 OAuth 계정은 다른 회원에게도 연결할 수 없다`() {
        val identity = newIdentity()
        accounts.save(account(saveMember().requiredId(), identity))
        val otherId = saveMember().requiredId()

        assertThrows<DuplicateOAuthAccountException> { accounts.save(account(otherId, identity)) }
    }

    @Test
    fun `대소문자만 다른 제공자 사용자 ID 는 다른 계정이다`() {
        val memberId = saveMember().requiredId()
        val suffix = UUID.randomUUID()
        val upper = OAuthIdentity(OAuthProvider.NAVER, "ABC-$suffix")
        val lower = OAuthIdentity(OAuthProvider.NAVER, "abc-$suffix")
        accounts.save(account(memberId, upper))

        assertThat(accounts.findByIdentity(lower)).isNull()
        accounts.save(account(memberId, lower))

        assertThat(accounts.findByIdentity(lower)?.identity).isEqualTo(lower)
    }

    @Test
    fun `없는 회원에게 연결하는 오류는 중복 계정으로 바꾸지 않는다`() {
        assertThrows<DataIntegrityViolationException> { accounts.save(account(-1, newIdentity())) }
    }

    @Test
    fun `회원의 모든 OAuth 연결만 삭제한다`() {
        val memberId = saveMember().requiredId()
        val identities = listOf(newIdentity(), newIdentity())
        identities.forEach { accounts.save(account(memberId, it)) }
        val otherIdentity = newIdentity()
        accounts.save(account(saveMember().requiredId(), otherIdentity))

        TransactionTemplate(transactionManager).executeWithoutResult { accounts.deleteAllByMemberId(memberId) }

        assertThat(identities.mapNotNull(accounts::findByIdentity)).isEmpty()
        assertThat(accounts.findByIdentity(otherIdentity)).isNotNull()
    }

    @Test
    fun `조회 후 다른 트랜잭션이 탈퇴시킨 회원은 덮어쓸 수 없다`() {
        val memberId = saveMember().requiredId()

        val exception =
            assertThrows<BusinessException> {
                TransactionTemplate(transactionManager).executeWithoutResult {
                    val stale = find(memberId)
                    withdrawInNewTransaction(memberId)
                    stale.changeNickname("새이름", LATER)
                    members.save(stale)
                }
            }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.CONFLICT)
        assertThat(find(memberId).status).isEqualTo(MemberStatus.WITHDRAWN)
    }

    private fun withdrawInNewTransaction(memberId: Long) {
        val transaction = TransactionTemplate(transactionManager)
        transaction.propagationBehavior = TransactionDefinition.PROPAGATION_REQUIRES_NEW
        transaction.executeWithoutResult { members.save(find(memberId).apply { withdraw(LATER) }) }
    }

    private fun saveMember(): Member = members.save(MemberFixture.create(now = NOW))

    private fun find(id: Long): Member = requireNotNull(members.findById(id))

    private fun Member.requiredId(): Long = requireNotNull(id)

    private fun newIdentity() = OAuthIdentity(OAuthProvider.NAVER, UUID.randomUUID().toString())

    private fun account(
        memberId: Long,
        identity: OAuthIdentity,
    ) = MemberOAuthAccount(id = null, memberId, identity, NOW)

    private companion object {
        val NOW: Instant = Instant.parse("2026-12-27T01:02:03.123456Z")
        val LATER: Instant = Instant.parse("2026-12-28T01:02:03.654321Z")
    }
}
