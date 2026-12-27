package com.ieum.member.application.service

import com.ieum.member.application.port.input.IssuedRefreshToken
import com.ieum.member.application.port.input.OAuthLoginCommand
import com.ieum.member.application.port.input.OAuthLoginStart
import com.ieum.member.application.port.input.OAuthLoginUseCase
import com.ieum.member.application.port.input.RegisterMemberCommand
import com.ieum.member.application.port.input.RegisterMemberUseCase
import com.ieum.member.application.port.output.MemberOAuthAccountRepository
import com.ieum.member.application.port.output.OAuthClient
import com.ieum.member.application.port.output.OAuthUserProfile
import com.ieum.member.domain.auth.OAuthLoginException
import com.ieum.member.domain.auth.OAuthLoginException.Reason
import com.ieum.member.domain.member.DuplicateOAuthAccountException
import com.ieum.member.domain.member.Member
import org.springframework.stereotype.Service
import java.util.UUID

/** 제공자가 느릴 때 DB 커넥션을 붙잡지 않도록 이 클래스에는 트랜잭션을 걸지 않는다. */
@Service
class OAuthLoginService(
    private val oauthClient: OAuthClient,
    private val oauthAccountRepository: MemberOAuthAccountRepository,
    private val registerMemberUseCase: RegisterMemberUseCase,
    private val authTokenService: AuthTokenService,
) : OAuthLoginUseCase {
    override fun start(): OAuthLoginStart {
        val state = SecureTokens.generate()
        return OAuthLoginStart(oauthClient.authorizationUri(state), state)
    }

    override fun login(command: OAuthLoginCommand): IssuedRefreshToken {
        val state = verifiedState(command)
        if (command.error == ACCESS_DENIED) {
            throw OAuthLoginException(Reason.CANCELLED, "사용자가 로그인을 취소했습니다.")
        }
        if (command.error != null) {
            val code = OAuthLoginException.errorCode(command.error)
            throw OAuthLoginException(Reason.FAILED, "네이버가 콜백으로 오류를 보냈습니다. $code")
        }
        if (command.code.isNullOrBlank()) {
            throw OAuthLoginException(Reason.FAILED, "콜백에 인가 코드가 없습니다.")
        }
        val profile = oauthClient.fetchUserProfile(command.code, state)
        return authTokenService.startSession(findOrRegister(profile))
    }

    // 남이 보낸 콜백 링크로 그 사람의 계정에 로그인되지 않도록 이 브라우저가 시작한 로그인인지 확인한다 (ADR 0007)
    private fun verifiedState(command: OAuthLoginCommand): String {
        val expected = command.expectedState
        val actual = command.state
        if (expected.isNullOrBlank() || actual == null || !SecureTokens.matches(expected, actual)) {
            throw OAuthLoginException(Reason.INVALID_STATE, "state 가 일치하지 않습니다.")
        }
        return actual
    }

    // 회원이 이음에서 바꾼 값을 지키기 위해 제공자의 닉네임과 이미지는 가입할 때만 쓴다
    private fun findOrRegister(profile: OAuthUserProfile): Long =
        findMemberId(profile) ?: try {
            val member =
                registerMemberUseCase.register(
                    RegisterMemberCommand(
                        nickname = profile.nickname?.takeIf(Member::isValidNickname) ?: generatedNickname(),
                        profileImage = profile.profileImage?.takeIf(Member::isValidProfileImage),
                        identity = profile.identity,
                    ),
                )
            requireNotNull(member.id) { "가입한 회원에 ID 가 없습니다." }
        } catch (exception: DuplicateOAuthAccountException) {
            // 같은 계정의 첫 로그인이 동시에 들어오면 먼저 가입한 회원으로 로그인한다
            findMemberId(profile) ?: throw exception
        }

    private fun findMemberId(profile: OAuthUserProfile): Long? =
        oauthAccountRepository.findByIdentity(profile.identity)?.memberId

    private fun generatedNickname(): String = "이음회원-${UUID.randomUUID().toString().take(8)}"

    private companion object {
        const val ACCESS_DENIED = "access_denied"
    }
}
