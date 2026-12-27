package com.ieum.member.application.service

import com.ieum.member.application.port.input.ChangeNicknameUseCase
import com.ieum.member.application.port.input.GetMemberUseCase
import com.ieum.member.application.port.input.RegisterMemberCommand
import com.ieum.member.application.port.input.RegisterMemberUseCase
import com.ieum.member.application.port.input.WithdrawMemberUseCase
import com.ieum.member.application.port.output.MemberOAuthAccountRepository
import com.ieum.member.application.port.output.MemberRepository
import com.ieum.member.application.port.output.RefreshTokenRepository
import com.ieum.member.domain.exception.BusinessException
import com.ieum.member.domain.exception.ErrorCode
import com.ieum.member.domain.member.DuplicateOAuthAccountException
import com.ieum.member.domain.member.Member
import com.ieum.member.domain.member.MemberOAuthAccount
import com.ieum.member.domain.member.OAuthIdentity
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit

@Service
class MemberService(
    private val memberRepository: MemberRepository,
    private val oauthAccountRepository: MemberOAuthAccountRepository,
    private val refreshTokenRepository: RefreshTokenRepository,
    private val clock: Clock,
) : RegisterMemberUseCase,
    GetMemberUseCase,
    ChangeNicknameUseCase,
    WithdrawMemberUseCase {
    @Transactional
    override fun register(command: RegisterMemberCommand): Member {
        // 동시 요청은 이 확인을 함께 통과할 수 있고, 그때는 DB 의 Unique 제약이 막는다
        if (oauthAccountRepository.findByIdentity(command.identity) != null) {
            throw DuplicateOAuthAccountException()
        }
        val now = now()
        val member = memberRepository.save(Member.create(command.nickname, command.profileImage, now))
        val memberId = requireNotNull(member.id) { "저장한 회원에 ID 가 없습니다." }
        oauthAccountRepository.save(MemberOAuthAccount(id = null, memberId, command.identity, now))
        return member
    }

    @Transactional(readOnly = true)
    override fun getById(memberId: Long): Member = findMember(memberId)

    @Transactional(readOnly = true)
    override fun getByOAuthIdentity(identity: OAuthIdentity): Member {
        val account = oauthAccountRepository.findByIdentity(identity) ?: throw memberNotFound()
        return findMember(account.memberId)
    }

    @Transactional
    override fun changeNickname(
        memberId: Long,
        nickname: String,
    ): Member {
        val member = findMember(memberId)
        member.changeNickname(nickname, now())
        return memberRepository.save(member)
    }

    @Transactional
    override fun withdraw(memberId: Long) {
        val member = findMember(memberId)
        val now = now()
        member.withdraw(now)
        // 재발급과 같은 순서(토큰, 회원)로 잠가야 교착 상태가 생기지 않는다
        refreshTokenRepository.revokeAllByMemberId(memberId, now)
        memberRepository.save(member)
        oauthAccountRepository.deleteAllByMemberId(memberId)
    }

    private fun findMember(memberId: Long): Member = memberRepository.findById(memberId) ?: throw memberNotFound()

    private fun memberNotFound() = BusinessException(ErrorCode.NOT_FOUND, "회원을 찾을 수 없습니다.")

    // DB 의 DATETIME(6) 보다 정밀한 값을 쓰면 저장 직후의 응답과 다시 조회한 응답이 달라진다
    private fun now(): Instant = clock.instant().truncatedTo(ChronoUnit.MICROS)
}
