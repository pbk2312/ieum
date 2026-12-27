package com.ieum.member.application.service

import com.ieum.member.application.port.output.MemberOAuthAccountRepository
import com.ieum.member.application.port.output.MemberRepository
import com.ieum.member.application.port.output.RefreshTokenRepository
import com.ieum.member.domain.auth.RefreshToken
import com.ieum.member.domain.member.DuplicateOAuthAccountException
import com.ieum.member.domain.member.Member
import com.ieum.member.domain.member.MemberOAuthAccount
import com.ieum.member.domain.member.OAuthIdentity
import java.time.Instant

/** 저장하지 않은 변경이 조회 결과에 섞이지 않도록 항상 복사본을 주고받는다. */
class FakeMemberRepository : MemberRepository {
    private val members = linkedMapOf<Long, Member>()

    val count: Int get() = members.size

    override fun save(member: Member): Member {
        val id = member.id ?: (members.size + 1L)
        members[id] = member.copyWith(id)
        return member.copyWith(id)
    }

    override fun findById(id: Long): Member? = members[id]?.copyWith(id)

    private fun Member.copyWith(id: Long): Member =
        Member.restore(id, nickname, profileImage, status, createdAt, updatedAt)
}

class FakeMemberOAuthAccountRepository : MemberOAuthAccountRepository {
    private val accounts = mutableListOf<MemberOAuthAccount>()

    override fun save(account: MemberOAuthAccount): MemberOAuthAccount {
        if (findByIdentity(account.identity) != null) throw DuplicateOAuthAccountException()
        val saved = MemberOAuthAccount(accounts.size + 1L, account.memberId, account.identity, account.createdAt)
        accounts += saved
        return saved
    }

    override fun findByIdentity(identity: OAuthIdentity): MemberOAuthAccount? =
        accounts.find { it.identity == identity }

    override fun deleteAllByMemberId(memberId: Long) {
        accounts.removeIf { it.memberId == memberId }
    }
}

class FakeRefreshTokenRepository : RefreshTokenRepository {
    private val tokens = linkedMapOf<Long, RefreshToken>()

    val all: List<RefreshToken> get() = tokens.values.toList()

    override fun save(token: RefreshToken): RefreshToken {
        val saved = token.copyWith(id = token.id ?: (tokens.size + 1L))
        tokens[requireNotNull(saved.id)] = saved
        return saved
    }

    override fun findByTokenHashForUpdate(tokenHash: String): RefreshToken? =
        tokens.values.find { it.tokenHash == tokenHash }?.let { it.copyWith() }

    override fun revokeFamily(
        familyId: String,
        now: Instant,
    ) = revoke(now) { it.familyId == familyId }

    override fun revokeAllByMemberId(
        memberId: Long,
        now: Instant,
    ) = revoke(now) { it.memberId == memberId }

    private fun revoke(
        now: Instant,
        condition: (RefreshToken) -> Boolean,
    ) = tokens.replaceAll { _, token -> if (condition(token)) token.copyWith(revokedAt = now) else token }

    private fun RefreshToken.copyWith(
        id: Long? = this.id,
        revokedAt: Instant? = this.revokedAt,
    ) = RefreshToken(id, memberId, familyId, tokenHash, createdAt, expiresAt, usedAt, revokedAt)
}
