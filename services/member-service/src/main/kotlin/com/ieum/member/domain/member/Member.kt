package com.ieum.member.domain.member

import com.ieum.member.domain.exception.BusinessException
import com.ieum.member.domain.exception.ErrorCode
import java.net.URI
import java.net.URISyntaxException
import java.time.Instant

class Member private constructor(
    val id: Long?,
    nickname: String,
    profileImage: String?,
    status: MemberStatus,
    val createdAt: Instant,
    updatedAt: Instant,
) {
    var nickname: String = nickname
        private set
    var profileImage: String? = profileImage
        private set
    var status: MemberStatus = status
        private set
    var updatedAt: Instant = updatedAt
        private set

    fun changeNickname(
        nickname: String,
        now: Instant,
    ) {
        requireActive()
        this.nickname = normalizeNickname(nickname)
        updatedAt = now
    }

    /** 다른 서비스가 ID 로 참조하므로 회원은 남기고 개인정보만 지운다. */
    fun withdraw(now: Instant) {
        requireActive()
        status = MemberStatus.WITHDRAWN
        nickname = WITHDRAWN_NICKNAME
        profileImage = null
        updatedAt = now
    }

    private fun requireActive() {
        if (status != MemberStatus.ACTIVE) {
            throw BusinessException(ErrorCode.CONFLICT, "이미 탈퇴한 회원입니다.")
        }
    }

    companion object {
        private const val WITHDRAWN_NICKNAME = "탈퇴한 회원"
        private const val MAX_PROFILE_IMAGE_LENGTH = 2048
        private val NICKNAME_LENGTH = 2..20
        private val PROFILE_IMAGE_SCHEMES = setOf("http", "https")

        fun create(
            nickname: String,
            profileImage: String?,
            now: Instant,
        ): Member {
            if (profileImage != null) validateProfileImage(profileImage)
            return Member(
                id = null,
                nickname = normalizeNickname(nickname),
                profileImage = profileImage,
                status = MemberStatus.ACTIVE,
                createdAt = now,
                updatedAt = now,
            )
        }

        /** 저장된 값을 복원한다. 규칙이 바뀌어도 기존 회원을 읽을 수 있도록 검증하지 않는다. */
        fun restore(
            id: Long,
            nickname: String,
            profileImage: String?,
            status: MemberStatus,
            createdAt: Instant,
            updatedAt: Instant,
        ): Member = Member(id, nickname, profileImage, status, createdAt, updatedAt)

        private fun normalizeNickname(nickname: String): String {
            val trimmed = nickname.trim()
            if (trimmed.length !in NICKNAME_LENGTH || trimmed.any(Char::isISOControl)) {
                throw BusinessException(
                    ErrorCode.INVALID_INPUT,
                    "닉네임은 ${NICKNAME_LENGTH.first}자 이상 ${NICKNAME_LENGTH.last}자 이하여야 하며 제어 문자를 쓸 수 없습니다.",
                )
            }
            return trimmed
        }

        private fun validateProfileImage(profileImage: String) {
            if (profileImage.length > MAX_PROFILE_IMAGE_LENGTH || !isHttpUrl(profileImage)) {
                throw BusinessException(
                    ErrorCode.INVALID_INPUT,
                    "프로필 이미지는 ${MAX_PROFILE_IMAGE_LENGTH}자 이하의 http 또는 https URL 이어야 합니다.",
                )
            }
        }

        private fun isHttpUrl(value: String): Boolean =
            try {
                val uri = URI(value)
                uri.scheme?.lowercase() in PROFILE_IMAGE_SCHEMES && !uri.host.isNullOrBlank()
            } catch (_: URISyntaxException) {
                false
            }
    }
}
