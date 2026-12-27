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
        private const val ZERO_WIDTH_JOINER = '\u200D'
        private val VARIATION_SELECTORS = '\uFE00'..'\uFE0F'

        /** 유니코드 분류는 서식 문자가 아니지만 화면에는 빈칸으로 보인다. */
        private val BLANK_CODE_POINTS = setOf(0x034F, 0x115F, 0x1160, 0x2800, 0x3164, 0xFFA0)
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

        fun isValidNickname(nickname: String): Boolean {
            val trimmed = nickname.trim()
            return trimmed.length <= NICKNAME_LENGTH.last &&
                trimmed.count(::isVisible) >= NICKNAME_LENGTH.first &&
                trimmed.codePoints().noneMatch(::isForbidden)
        }

        fun isValidProfileImage(profileImage: String): Boolean =
            profileImage.length <= MAX_PROFILE_IMAGE_LENGTH && isHttpUrl(profileImage)

        private fun normalizeNickname(nickname: String): String {
            if (!isValidNickname(nickname)) {
                throw BusinessException(
                    ErrorCode.INVALID_INPUT,
                    "닉네임은 ${NICKNAME_LENGTH.first}자 이상 ${NICKNAME_LENGTH.last}자 이하여야 하며 제어 문자나 보이지 않는 문자를 쓸 수 없습니다.",
                )
            }
            return nickname.trim()
        }

        private fun isVisible(char: Char): Boolean =
            !char.isWhitespace() && char != ZERO_WIDTH_JOINER && char !in VARIATION_SELECTORS

        /** U+200D 는 서식 문자지만 가족 이모지처럼 여러 이모지를 하나로 묶을 때 필요하다. */
        private fun isForbidden(codePoint: Int): Boolean =
            Character.isISOControl(codePoint) ||
                codePoint in BLANK_CODE_POINTS ||
                (Character.getType(codePoint) == Character.FORMAT.toInt() && codePoint != ZERO_WIDTH_JOINER.code)

        private fun validateProfileImage(profileImage: String) {
            if (!isValidProfileImage(profileImage)) {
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
