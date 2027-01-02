package com.ieum.planning.domain.place

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import com.ieum.planning.fixture.PlaceFixture.MAP_URL
import com.ieum.planning.fixture.PlaceFixture.place
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

class PlaceTest {
    @Test
    fun `이름과 메모의 앞뒤 빈칸을 지우고 빈 링크와 메모는 없는 것으로 본다`() {
        assertThat(Place.of(" 대림창고 ", MAP_URL, " 2층 자리 넓음 ")).isEqualTo(place())
        assertThat(Place.of("봄", " ", " ")).isEqualTo(Place("봄", null, null))
        assertThat(Place.of("봄", null, null)).isEqualTo(Place("봄", null, null))
    }

    @ParameterizedTest
    @ValueSource(strings = ["", " ", "대림\n창고", "대림\u200B창고", "\u3164"])
    fun `비었거나 보이지 않는 문자가 있는 이름은 쓸 수 없다`(name: String) {
        assertInvalid { Place.of(name, null, null) }
    }

    @Test
    fun `이름은 50자, 메모는 100자까지 쓸 수 있다`() {
        Place.of("가".repeat(50), null, "가".repeat(100))

        assertInvalid { Place.of("가".repeat(51), null, null) }
        assertInvalid { Place.of("봄", null, "가".repeat(101)) }
    }

    @Test
    fun `메모에 줄바꿈과 보이지 않는 문자를 쓸 수 없다`() {
        assertInvalid { Place.of("봄", null, "1층\n2층") }
        assertInvalid { Place.of("봄", null, "1층\u202E2층") }
    }

    @ParameterizedTest
    @CsvSource(
        "대림창고, https://naver.me/a, 대림창고 성수점, https://naver.me/a, true",
        "스타벅스, https://naver.me/a, 스타벅스, https://naver.me/b, false",
        "스타벅스, https://naver.me/a, 스타벅스, , false",
        "Blue Bottle, , blue bottle, , true",
        "대림창고, , 어니언, , false",
    )
    fun `링크가 같거나 둘 다 링크 없이 이름이 같으면 같은 장소다`(
        name: String,
        url: String?,
        otherName: String,
        otherUrl: String?,
        expected: Boolean,
    ) {
        val first = place(name, url)
        val second = place(otherName, otherUrl)

        assertThat(first.isSamePlace(second)).isEqualTo(expected)
        assertThat(second.isSamePlace(first)).isEqualTo(expected)
    }

    private fun assertInvalid(block: () -> Unit) {
        assertThat(assertThrows<BusinessException> { block() }.errorCode).isEqualTo(ErrorCode.INVALID_INPUT)
    }
}
