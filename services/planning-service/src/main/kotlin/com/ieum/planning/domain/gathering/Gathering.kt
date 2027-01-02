package com.ieum.planning.domain.gathering

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import java.time.Instant

class Gathering private constructor(
    val id: Long?,
    name: String,
    description: String?,
    val ownerId: Long,
    inviteCode: InviteCode,
    val createdAt: Instant,
    updatedAt: Instant,
) {
    var name: String = name
        private set
    var description: String? = description
        private set
    var inviteCode: InviteCode = inviteCode
        private set
    var updatedAt: Instant = updatedAt
        private set

    /** null 인 값은 그대로 둔다. 설명은 빈 문자열을 받으면 지운다. */
    fun changeDetails(
        name: String?,
        description: String?,
        now: Instant,
    ) {
        val newName = if (name == null) this.name else normalizeName(name)
        val newDescription = if (description == null) this.description else normalizeDescription(description)
        this.name = newName
        this.description = newDescription
        updatedAt = now
    }

    fun reissueInviteCode(now: Instant) {
        inviteCode = InviteCode.generate()
        updatedAt = now
    }

    fun isOwner(memberId: Long): Boolean = ownerId == memberId

    fun requireOwner(memberId: Long) {
        if (!isOwner(memberId)) {
            throw BusinessException(ErrorCode.FORBIDDEN, "모임장만 할 수 있습니다.")
        }
    }

    fun requireCanJoin(participantCount: Int) {
        if (participantCount >= MAX_PARTICIPANTS) {
            throw BusinessException(ErrorCode.CONFLICT, "모임의 정원 ${MAX_PARTICIPANTS}명이 찼습니다.")
        }
    }

    fun requireCanLeave(memberId: Long) {
        if (isOwner(memberId)) {
            throw BusinessException(ErrorCode.CONFLICT, "모임장은 모임에서 나갈 수 없습니다.")
        }
    }

    companion object {
        const val MAX_PARTICIPANTS = 30
        private val NAME_LENGTH = 2..30
        private const val MAX_DESCRIPTION_LENGTH = 500
        private const val ZERO_WIDTH_JOINER = '\u200D'
        private val VARIATION_SELECTORS = '\uFE00'..'\uFE0F'
        private val LINE_CODE_POINTS = setOf('\n'.code, '\r'.code, '\t'.code)

        /** 유니코드 분류는 서식 문자가 아니지만 화면에는 빈칸으로 보인다. */
        private val BLANK_CODE_POINTS = setOf(0x034F, 0x115F, 0x1160, 0x2800, 0x3164, 0xFFA0)

        fun create(
            name: String,
            description: String?,
            ownerId: Long,
            now: Instant,
        ): Gathering =
            Gathering(
                id = null,
                name = normalizeName(name),
                description = description?.let(::normalizeDescription),
                ownerId = ownerId,
                inviteCode = InviteCode.generate(),
                createdAt = now,
                updatedAt = now,
            )

        /** 저장된 값을 복원한다. 규칙이 바뀌어도 기존 모임을 읽을 수 있도록 검증하지 않는다. */
        fun restore(
            id: Long,
            name: String,
            description: String?,
            ownerId: Long,
            inviteCode: InviteCode,
            createdAt: Instant,
            updatedAt: Instant,
        ): Gathering = Gathering(id, name, description, ownerId, inviteCode, createdAt, updatedAt)

        private fun normalizeName(name: String): String {
            val trimmed = name.trim()
            val valid =
                trimmed.length <= NAME_LENGTH.last &&
                    trimmed.count(::isVisible) >= NAME_LENGTH.first &&
                    trimmed.codePoints().noneMatch(::isForbidden)
            if (!valid) {
                throw BusinessException(
                    ErrorCode.INVALID_INPUT,
                    "모임 이름은 ${NAME_LENGTH.first}자 이상 ${NAME_LENGTH.last}자 이하여야 하며 제어 문자나 보이지 않는 문자를 쓸 수 없습니다.",
                )
            }
            return trimmed
        }

        private fun normalizeDescription(description: String): String? {
            val trimmed = description.trim()
            val valid =
                trimmed.length <= MAX_DESCRIPTION_LENGTH &&
                    trimmed.codePoints().noneMatch { it !in LINE_CODE_POINTS && isForbidden(it) }
            if (!valid) {
                throw BusinessException(
                    ErrorCode.INVALID_INPUT,
                    "모임 설명은 ${MAX_DESCRIPTION_LENGTH}자 이하여야 하며 제어 문자나 보이지 않는 문자를 쓸 수 없습니다.",
                )
            }
            return trimmed.ifEmpty { null }
        }

        private fun isVisible(char: Char): Boolean =
            !char.isWhitespace() && char != ZERO_WIDTH_JOINER && char !in VARIATION_SELECTORS

        /** U+200D 는 서식 문자지만 가족 이모지처럼 여러 이모지를 하나로 묶을 때 필요하다. */
        private fun isForbidden(codePoint: Int): Boolean =
            Character.isISOControl(codePoint) ||
                codePoint in BLANK_CODE_POINTS ||
                (Character.getType(codePoint) == Character.FORMAT.toInt() && codePoint != ZERO_WIDTH_JOINER.code)
    }
}
