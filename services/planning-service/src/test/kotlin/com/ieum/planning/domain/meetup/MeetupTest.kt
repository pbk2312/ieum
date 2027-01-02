package com.ieum.planning.domain.meetup

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.Instant

class MeetupTest {
    @Test
    fun `이름의 앞뒤 공백을 지운다`() {
        assertThat(create(" 1월 산행 ").name).isEqualTo("1월 산행")
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "가", "가\n나", "가나\u200B", "가나다라마바사아자차카타파하가나다라마바사아자차카타파하가나다"])
    fun `잘못된 이름으로 만들거나 바꿀 수 없다`(name: String) {
        val meetup = create("1월 산행")

        listOf({ create(name) }, { meetup.rename(name) }).forEach { block ->
            val exception = assertThrows<BusinessException> { block() }
            assertThat(exception.errorCode).isEqualTo(ErrorCode.INVALID_INPUT)
            assertThat(exception.message).startsWith("약속 이름은")
        }
        assertThat(meetup.name).isEqualTo("1월 산행")
    }

    private fun create(name: String): Meetup =
        Meetup.create(
            gatheringId = 1,
            name = name,
            creatorId = 2,
            meetupCount = 0,
            now = Instant.parse("2027-01-02T00:00:00Z"),
        )
}
