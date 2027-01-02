package com.ieum.planning.application.service

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import com.ieum.planning.domain.schedule.Schedule
import com.ieum.planning.fixture.FakeGatheringParticipantRepository
import com.ieum.planning.fixture.FakeGatheringRepository
import com.ieum.planning.fixture.FakeScheduleRepository
import com.ieum.planning.fixture.ScheduleFixture.slot
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class ScheduleServiceTest {
    private val participants = FakeGatheringParticipantRepository()
    private val gatherings = FakeGatheringRepository(participants)
    private val schedules = FakeScheduleRepository()
    private val access = GatheringAccess(gatherings, participants)

    // 한국은 1월 3일 0시 30분이다
    private val clock = Clock.fixed(Instant.parse("2027-01-02T15:30:00Z"), ZoneOffset.UTC)
    private val gatheringService = GatheringService(gatherings, participants, schedules, access, clock)
    private val service = ScheduleService(access, schedules, clock)
    private val gatheringId = createGathering()

    @Test
    fun `오늘은 한국 날짜로 판단한다`() {
        assertError(ErrorCode.INVALID_INPUT) {
            service.propose(gatheringId, MEMBER, slot(LocalDate.parse("2027-01-02")))
        }
        assertThat(service.propose(gatheringId, MEMBER, slot(LocalDate.parse("2027-01-03"))).candidates).hasSize(1)
    }

    @Test
    fun `되는 후보에 모두 투표하고 취소할 수 있다`() {
        val first = propose("10:00")
        val second = propose("19:00")

        repeat(2) { service.vote(gatheringId, MEMBER, first) }
        service.vote(gatheringId, MEMBER, second)
        assertThat(service.vote(gatheringId, OWNER, first).voters())
            .containsExactly(listOf(MEMBER, OWNER), listOf(MEMBER))

        repeat(2) { service.cancelVote(gatheringId, MEMBER, first) }
        assertThat(service.get(gatheringId, OWNER).voters()).containsExactly(listOf(OWNER), listOf(MEMBER))
    }

    @Test
    fun `확정을 취소하면 다시 투표할 수 있다`() {
        val candidate = propose("19:00")

        repeat(2) { assertThat(service.confirm(gatheringId, OWNER, candidate).confirmed?.id).isEqualTo(candidate) }
        assertError(ErrorCode.CONFLICT) { service.vote(gatheringId, MEMBER, candidate) }

        repeat(2) { assertThat(service.cancelConfirmation(gatheringId, OWNER).confirmed).isNull() }
        assertThat(service.vote(gatheringId, MEMBER, candidate).voters()).containsExactly(listOf(MEMBER))
    }

    @Test
    fun `모임장은 다른 참여자가 올린 후보를 삭제할 수 있다`() {
        val candidate = propose("19:00")

        assertThat(service.removeCandidate(gatheringId, OWNER, candidate).candidates).isEmpty()
    }

    @Test
    fun `확정한 뒤에는 투표를 취소하거나 후보를 삭제할 수 없다`() {
        val candidate = propose("19:00")
        service.vote(gatheringId, MEMBER, candidate)
        service.confirm(gatheringId, OWNER, candidate)

        assertError(ErrorCode.CONFLICT) { service.cancelVote(gatheringId, MEMBER, candidate) }
        assertError(ErrorCode.CONFLICT) { service.removeCandidate(gatheringId, MEMBER, candidate) }
        assertThat(service.get(gatheringId, MEMBER).voters()).containsExactly(listOf(MEMBER))
    }

    @Test
    fun `한국 날짜로 지난 후보는 확정할 수 없다`() {
        val candidate = propose("19:00")
        val lastMoment = serviceAt("2027-01-16T14:59:59Z")
        val nextDay = serviceAt("2027-01-16T15:00:00Z")

        assertError(ErrorCode.CONFLICT) { nextDay.confirm(gatheringId, OWNER, candidate) }
        assertThat(lastMoment.confirm(gatheringId, OWNER, candidate).confirmed?.id).isEqualTo(candidate)
    }

    @Test
    fun `나가거나 내보낸 회원의 표만 지우고 후보와 확정은 남긴다`() {
        val candidate = propose("19:00")
        listOf(OWNER, MEMBER, OTHER).forEach { service.vote(gatheringId, it, candidate) }
        service.confirm(gatheringId, OWNER, candidate)

        gatheringService.leave(gatheringId, MEMBER)
        gatheringService.removeParticipant(gatheringId, OWNER, OTHER)

        val schedule = service.get(gatheringId, OWNER)
        assertThat(schedule.voters()).containsExactly(listOf(OWNER))
        assertThat(schedule.confirmed?.id).isEqualTo(candidate)
    }

    @Test
    fun `모임을 삭제하면 후보도 지운다`() {
        propose("19:00")

        gatheringService.delete(gatheringId, OWNER)

        assertThat(schedules.find(gatheringId).candidates).isEmpty()
    }

    @Test
    fun `다른 모임의 후보는 찾을 수 없다`() {
        val candidate = propose("19:00")
        val other = createGathering()

        assertError(ErrorCode.NOT_FOUND) { service.vote(other, MEMBER, candidate) }
        assertError(ErrorCode.NOT_FOUND) { service.cancelVote(other, MEMBER, candidate) }
        assertError(ErrorCode.NOT_FOUND) { service.removeCandidate(other, OWNER, candidate) }
        assertError(ErrorCode.NOT_FOUND) { service.confirm(other, OWNER, candidate) }
    }

    private fun serviceAt(now: String) =
        ScheduleService(access, schedules, Clock.fixed(Instant.parse(now), ZoneOffset.UTC))

    private fun createGathering(): Long {
        val gathering = gatheringService.create(OWNER, "주말 등산", null).gathering
        listOf(MEMBER, OTHER).forEach { gatheringService.join(gathering.inviteCode, it) }
        return requireNotNull(gathering.id)
    }

    private fun propose(time: String): Long =
        service
            .propose(gatheringId, MEMBER, slot(startTime = time))
            .candidates
            .mapNotNull { it.id }
            .max()

    private fun Schedule.voters() = candidates.map { it.voterIds }

    private fun assertError(
        expected: ErrorCode,
        block: () -> Unit,
    ) {
        assertThat(assertThrows<BusinessException> { block() }.errorCode).isEqualTo(expected)
    }

    private companion object {
        const val OWNER = 1L
        const val MEMBER = 2L
        const val OTHER = 3L
    }
}
