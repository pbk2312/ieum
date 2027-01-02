package com.ieum.planning.domain.text

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode

/** 회원이 입력해 화면에 보이는 글자의 공통 규칙. */
object DisplayText {
    private val NAME_LENGTH = 2..30
    private const val ZERO_WIDTH_JOINER = '\u200D'
    private val VARIATION_SELECTORS = '\uFE00'..'\uFE0F'

    /** 유니코드 분류는 서식 문자가 아니지만 화면에는 빈칸으로 보인다. */
    private val BLANK_CODE_POINTS = setOf(0x034F, 0x115F, 0x1160, 0x2800, 0x3164, 0xFFA0)

    /** [owner] 는 오류 문구에서 이름의 주인을 가리킨다. 예: 모임, 약속 */
    fun normalizeName(
        owner: String,
        name: String,
        length: IntRange = NAME_LENGTH,
    ): String {
        val trimmed = name.trim()
        val valid =
            trimmed.length <= length.last &&
                trimmed.count(::isVisible) >= length.first &&
                trimmed.codePoints().noneMatch(::isForbidden)
        if (!valid) {
            throw BusinessException(
                ErrorCode.INVALID_INPUT,
                "$owner 이름은 ${length.first}자 이상 ${length.last}자 이하여야 하며 제어 문자나 보이지 않는 문자를 쓸 수 없습니다.",
            )
        }
        return trimmed
    }

    /** U+200D 는 서식 문자지만 가족 이모지처럼 여러 이모지를 하나로 묶을 때 필요하다. */
    fun isForbidden(codePoint: Int): Boolean =
        Character.isISOControl(codePoint) ||
            codePoint in BLANK_CODE_POINTS ||
            (Character.getType(codePoint) == Character.FORMAT.toInt() && codePoint != ZERO_WIDTH_JOINER.code)

    private fun isVisible(char: Char): Boolean =
        !char.isWhitespace() && char != ZERO_WIDTH_JOINER && char !in VARIATION_SELECTORS
}
