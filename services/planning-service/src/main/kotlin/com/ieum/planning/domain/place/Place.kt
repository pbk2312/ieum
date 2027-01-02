package com.ieum.planning.domain.place

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import com.ieum.planning.domain.text.DisplayText

/** 회원이 직접 적은 장소. 링크와 메모는 없을 수 있다. */
data class Place(
    val name: String,
    val mapLink: MapLink?,
    val memo: String?,
) {
    /** 이름이 같아도 링크가 다르면 다른 지점일 수 있다. */
    fun isSamePlace(other: Place): Boolean =
        if (mapLink == null && other.mapLink == null) {
            name.equals(other.name, ignoreCase = true)
        } else {
            mapLink == other.mapLink
        }

    companion object {
        private val NAME_LENGTH = 1..50
        private const val MAX_MEMO_LENGTH = 100

        fun of(
            name: String,
            mapUrl: String?,
            memo: String?,
        ): Place =
            Place(
                name = DisplayText.normalizeName("장소", name, NAME_LENGTH),
                mapLink = mapUrl?.takeIf(String::isNotBlank)?.let(MapLink::of),
                memo = memo?.let(::normalizeMemo),
            )

        private fun normalizeMemo(memo: String): String? {
            val trimmed = memo.trim()
            if (trimmed.length > MAX_MEMO_LENGTH || trimmed.codePoints().anyMatch(DisplayText::isForbidden)) {
                throw BusinessException(
                    ErrorCode.INVALID_INPUT,
                    "메모는 ${MAX_MEMO_LENGTH}자 이하여야 하며 줄바꿈이나 보이지 않는 문자를 쓸 수 없습니다.",
                )
            }
            return trimmed.ifEmpty { null }
        }
    }
}
