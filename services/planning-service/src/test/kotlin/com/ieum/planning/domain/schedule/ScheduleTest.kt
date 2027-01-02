package com.ieum.planning.domain.schedule

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import com.ieum.planning.fixture.ScheduleFixture
import com.ieum.planning.fixture.ScheduleFixture.candidate
import com.ieum.planning.fixture.ScheduleFixture.slot
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import java.time.LocalDate

class ScheduleTest {
    @ParameterizedTest
    @ValueSource(strings = ["2027-01-02", "2028-01-02"])
    fun `오늘부터 1년이 되는 날까지 올릴 수 있다`(date: LocalDate) {
        val proposed = propose(Schedule(emptyList()), slot(date))

        assertThat(proposed.slot.date).isEqualTo(date)
        assertThat(proposed.proposerId).isEqualTo(MEMBER)
        assertThat(proposed.confirmedAt).isNull()
    }

    @ParameterizedTest
    @ValueSource(strings = ["2027-01-01", "2028-01-03"])
    fun `지난 날짜와 1년이 넘는 날짜는 올릴 수 없다`(date: LocalDate) {
        assertError(ErrorCode.INVALID_INPUT) { propose(Schedule(emptyList()), slot(date)) }
    }

    @ParameterizedTest
    @ValueSource(strings = ["19:00:01", "19:00:00.5"])
    fun `분보다 작은 단위의 시간은 올릴 수 없다`(time: String) {
        assertError(ErrorCode.INVALID_INPUT) { propose(Schedule(emptyList()), slot(startTime = time)) }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ["19:00"])
    fun `날짜와 시간이 모두 같은 후보는 올릴 수 없다`(time: String?) {
        val schedule = Schedule(listOf(candidate(slot = slot(startTime = time))))

        assertError(ErrorCode.CONFLICT) { propose(schedule, slot(startTime = time)) }
    }

    @Test
    fun `같은 날이라도 시간이 다르면 올릴 수 있다`() {
        val schedule = Schedule(listOf(candidate(slot = slot(startTime = null))))

        assertThat(propose(schedule, slot(startTime = "19:00")).slot).isEqualTo(slot(startTime = "19:00"))
    }

    @Test
    fun `후보는 20개까지 올릴 수 있다`() {
        fun scheduleOf(count: Int) =
            Schedule(
                (1..count).map { candidate(id = it.toLong(), slot = slot(ScheduleFixture.DATE.plusDays(it.toLong()))) },
            )

        propose(scheduleOf(19), slot())
        assertError(ErrorCode.CONFLICT) { propose(scheduleOf(20), slot()) }
    }

    @Test
    fun `후보는 날짜와 시간 순이고 시간이 없는 후보가 먼저다`() {
        val schedule =
            Schedule(
                listOf(
                    candidate(1, slot = slot(ScheduleFixture.DATE.plusDays(1), null)),
                    candidate(2, slot = slot(startTime = "19:00")),
                    candidate(3, slot = slot(startTime = "09:00")),
                    candidate(4, slot = slot(startTime = null)),
                ),
            )

        assertThat(schedule.candidates.map { it.id }).containsExactly(4, 3, 2, 1)
    }

    @Test
    fun `후보는 올린 사람과 모임장만 삭제할 수 있다`() {
        val schedule = Schedule(listOf(candidate(proposerId = MEMBER)))

        schedule.requireCanRemove(1, MEMBER, isOwner = false)
        schedule.requireCanRemove(1, OTHER, isOwner = true)
        assertError(ErrorCode.FORBIDDEN) { schedule.requireCanRemove(1, OTHER, isOwner = false) }
    }

    @Test
    fun `확정한 뒤에는 후보와 투표를 바꿀 수 없다`() {
        val schedule =
            Schedule(
                listOf(
                    candidate(1, confirmedAt = ScheduleFixture.CREATED_AT),
                    candidate(2, slot = slot(startTime = null)),
                ),
            )

        assertThat(schedule.confirmed?.id).isEqualTo(1)
        assertError(ErrorCode.CONFLICT) { propose(schedule, slot(startTime = "10:00")) }
        assertError(ErrorCode.CONFLICT) { schedule.requireCanVote(2) }
        assertError(ErrorCode.CONFLICT) { schedule.requireCanRemove(2, MEMBER, isOwner = true) }
        assertError(ErrorCode.CONFLICT) { schedule.requireCanConfirm(2, TODAY) }
    }

    @Test
    fun `지난 날짜의 후보는 확정할 수 없다`() {
        val schedule = Schedule(listOf(candidate(1)))

        schedule.requireCanConfirm(1, ScheduleFixture.DATE)
        assertError(ErrorCode.CONFLICT) { schedule.requireCanConfirm(1, ScheduleFixture.DATE.plusDays(1)) }
    }

    @Test
    fun `이미 확정한 후보는 날짜가 지나도 다시 확정할 수 있다`() {
        val schedule = Schedule(listOf(candidate(1, confirmedAt = ScheduleFixture.CREATED_AT)))

        schedule.requireCanConfirm(1, ScheduleFixture.DATE.plusDays(1))
    }

    @Test
    fun `이 모임에 없는 후보는 찾을 수 없다`() {
        val schedule = Schedule(listOf(candidate(1)))

        assertError(ErrorCode.NOT_FOUND) { schedule.requireCanVote(2) }
        assertError(ErrorCode.NOT_FOUND) { schedule.requireCanRemove(2, MEMBER, isOwner = true) }
        assertError(ErrorCode.NOT_FOUND) { schedule.requireCanConfirm(2, TODAY) }
    }

    private fun propose(
        schedule: Schedule,
        slot: ScheduleSlot,
    ) = schedule.propose(1, slot, MEMBER, TODAY, ScheduleFixture.CREATED_AT)

    private fun assertError(
        expected: ErrorCode,
        block: () -> Unit,
    ) {
        assertThat(assertThrows<BusinessException> { block() }.errorCode).isEqualTo(expected)
    }

    private companion object {
        const val MEMBER = 2L
        const val OTHER = 3L
        val TODAY: LocalDate = LocalDate.parse("2027-01-02")
    }
}
