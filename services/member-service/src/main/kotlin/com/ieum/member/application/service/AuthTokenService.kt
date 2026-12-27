package com.ieum.member.application.service

import com.ieum.member.application.port.input.IssuedRefreshToken
import com.ieum.member.application.port.input.IssuedTokens
import com.ieum.member.application.port.input.LogoutUseCase
import com.ieum.member.application.port.input.RefreshTokenUseCase
import com.ieum.member.application.port.output.MemberRepository
import com.ieum.member.application.port.output.RefreshTokenRepository
import com.ieum.member.application.port.output.TokenProvider
import com.ieum.member.domain.auth.InvalidRefreshTokenException
import com.ieum.member.domain.auth.RefreshToken
import com.ieum.member.domain.member.MemberStatus
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

@Service
class AuthTokenService(
    private val refreshTokenRepository: RefreshTokenRepository,
    private val memberRepository: MemberRepository,
    private val tokenProvider: TokenProvider,
    private val clock: Clock,
) : RefreshTokenUseCase,
    LogoutUseCase {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun startSession(memberId: Long): IssuedRefreshToken =
        issueRefreshToken(memberId, familyId = UUID.randomUUID().toString(), now())

    // 롤백하면 재사용을 감지하고 폐기한 토큰이 되살아난다
    @Transactional(noRollbackFor = [InvalidRefreshTokenException::class])
    override fun refresh(refreshToken: String?): IssuedTokens {
        val token = find(refreshToken) ?: throw InvalidRefreshTokenException()
        val now = now()
        if (token.isUsed) {
            log.warn(
                "사용한 Refresh Token 이 다시 와 로그인을 폐기합니다. memberId={} familyId={}",
                token.memberId,
                token.familyId,
            )
            refreshTokenRepository.revokeFamily(token.familyId, now)
            throw InvalidRefreshTokenException()
        }
        token.use(now)
        if (memberRepository.findById(token.memberId)?.status != MemberStatus.ACTIVE) {
            throw InvalidRefreshTokenException()
        }
        refreshTokenRepository.save(token)
        return IssuedTokens(
            accessToken = tokenProvider.issueAccessToken(token.memberId),
            refreshToken = issueRefreshToken(token.memberId, token.familyId, now),
        )
    }

    @Transactional
    override fun logout(refreshToken: String?) {
        find(refreshToken)?.let { refreshTokenRepository.revokeFamily(it.familyId, now()) }
    }

    private fun find(refreshToken: String?): RefreshToken? =
        refreshToken?.let { refreshTokenRepository.findByTokenHashForUpdate(SecureTokens.hash(it)) }

    private fun issueRefreshToken(
        memberId: Long,
        familyId: String,
        now: Instant,
    ): IssuedRefreshToken {
        val value = SecureTokens.generate()
        refreshTokenRepository.save(RefreshToken.issue(memberId, familyId, SecureTokens.hash(value), now))
        return IssuedRefreshToken(value, RefreshToken.VALIDITY)
    }

    private fun now(): Instant = clock.instant().truncatedTo(ChronoUnit.MICROS)
}
