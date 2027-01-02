package com.ieum.planning.application.service

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import com.ieum.planning.domain.schedule.Schedule
import com.ieum.planning.fixture.FakeGatheringParticipantRepository
import com.ieum.planning.fixture.FakeGatheringRepository
import com.ieum.planning.fixture.FakeMeetupRepository
import com.ieum.planning.fixture.FakePlaceRepository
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
    private val meetups = FakeMeetupRepository()
    private val schedules = FakeScheduleRepository(meetups)
    private val places = FakePlaceRepository(meetups)
    private val access = GatheringAccess(gatherings, participants)

    // 한국은 1월 3일 0시 30분이다
    private val clock = Clock.fixed(Instant.parse("2027-01-02T15:30:00Z"), ZoneOffset.UTC)
    private val gatheringService =
        GatheringService(gatherings, participants, meetups, schedules, places, access, clock)
    private val meetupService = MeetupService(access, meetups, schedules, places, clock)
    private val service = ScheduleService(access, meetups, schedules, clock)
    private val gatheringId = createGathering()
    private val meetupId = createMeetup()

    @Test
    fun `오늘은 한국 날짜로 판단한다`() {
        assertError(ErrorCode.INVALID_INPUT) {
            service.propose(gatheringId, meetupId, MEMBER, slot(LocalDate.parse("2027-01-02")))
        }
        assertThat(service.propose(gatheringId, meetupId, MEMBER, slot(LocalDate.parse("2027-01-03"))).candidates)
            .hasSize(1)
    }

    @Test
    fun `되는 후보에 모두 투표하고 취소할 수 있다`() {
        val first = propose("10:00")
        val second = propose("19:00")

        repeat(2) { service.vote(gatheringId, meetupId, MEMBER, first) }
        service.vote(gatheringId, meetupId, MEMBER, second)
        assertThat(service.vote(gatheringId, meetupId, OWNER, first).voters())
            .containsExactly(listOf(MEMBER, OWNER), listOf(MEMBER))

        repeat(2) { service.cancelVote(gatheringId, meetupId, MEMBER, first) }
        assertThat(service.get(gatheringId, meetupId, OWNER).voters()).containsExactly(listOf(OWNER), listOf(MEMBER))
    }

    @Test
    fun `확정을 취소하면 다시 투표할 수 있다`() {
        val candidate = propose("19:00")

        repeat(2) {
            assertThat(service.confirm(gatheringId, meetupId, OWNER, candidate).confirmed?.id).isEqualTo(candidate)
        }
        assertError(ErrorCode.CONFLICT) { service.vote(gatheringId, meetupId, MEMBER, candidate) }

        repeat(2) { assertThat(service.cancelConfirmation(gatheringId, meetupId, OWNER).confirmed).isNull() }
        assertThat(service.vote(gatheringId, meetupId, MEMBER, candidate).voters()).containsExactly(listOf(MEMBER))
    }

    @Test
    fun `모임장은 다른 참여자가 올린 후보를 삭제할 수 있다`() {
        val candidate = propose("19:00")

        assertThat(service.removeCandidate(gatheringId, meetupId, OWNER, candidate).candidates).isEmpty()
    }

    @Test
    fun `확정한 뒤에는 투표를 취소하거나 후보를 삭제할 수 없다`() {
        val candidate = propose("19:00")
        service.vote(gatheringId, meetupId, MEMBER, candidate)
        service.confirm(gatheringId, meetupId, OWNER, candidate)

        assertError(ErrorCode.CONFLICT) { service.cancelVote(gatheringId, meetupId, MEMBER, candidate) }
        assertError(ErrorCode.CONFLICT) { service.removeCandidate(gatheringId, meetupId, MEMBER, candidate) }
        assertThat(service.get(gatheringId, meetupId, MEMBER).voters()).containsExactly(listOf(MEMBER))
    }

    @Test
    fun `한국 날짜로 지난 후보는 확정할 수 없다`() {
        val candidate = propose("19:00")
        val lastMoment = serviceAt("2027-01-16T14:59:59Z")
        val nextDay = serviceAt("2027-01-16T15:00:00Z")

        assertError(ErrorCode.CONFLICT) { nextDay.confirm(gatheringId, meetupId, OWNER, candidate) }
        assertThat(lastMoment.confirm(gatheringId, meetupId, OWNER, candidate).confirmed?.id).isEqualTo(candidate)
    }

    @Test
    fun `한 모임의 약속마다 일정을 따로 정한다`() {
        val other = createMeetup()
        val candidate = propose("19:00")
        val otherCandidate = propose("19:00", other)

        service.confirm(gatheringId, meetupId, OWNER, candidate)
        assertThat(service.vote(gatheringId, other, MEMBER, otherCandidate).voters()).containsExactly(listOf(MEMBER))
        service.confirm(gatheringId, other, OWNER, otherCandidate)

        assertThat(service.get(gatheringId, meetupId, MEMBER).confirmed?.id).isEqualTo(candidate)
        assertThat(service.get(gatheringId, other, MEMBER).confirmed?.id).isEqualTo(otherCandidate)
    }

    @Test
    fun `나가거나 내보낸 회원의 표를 모든 약속에서 지우고 후보와 확정은 남긴다`() {
        val other = createMeetup()
        val candidate = propose("19:00")
        val otherCandidate = propose("19:00", other)
        listOf(OWNER, MEMBER, OTHER).forEach {
            service.vote(gatheringId, meetupId, it, candidate)
            service.vote(gatheringId, other, it, otherCandidate)
        }
        service.confirm(gatheringId, meetupId, OWNER, candidate)

        gatheringService.leave(gatheringId, MEMBER)
        gatheringService.removeParticipant(gatheringId, OWNER, OTHER)

        val schedule = service.get(gatheringId, meetupId, OWNER)
        assertThat(schedule.voters()).containsExactly(listOf(OWNER))
        assertThat(schedule.confirmed?.id).isEqualTo(candidate)
        assertThat(service.get(gatheringId, other, OWNER).voters()).containsExactly(listOf(OWNER))
    }

    @Test
    fun `모임을 삭제하면 약속과 후보도 지운다`() {
        propose("19:00")

        gatheringService.delete(gatheringId, OWNER)

        assertThat(meetups.findAll(gatheringId)).isEmpty()
        assertThat(schedules.find(meetupId).candidates).isEmpty()
    }

    @Test
    fun `다른 약속의 후보는 찾을 수 없다`() {
        val candidate = propose("19:00")
        val other = createMeetup()

        assertError(ErrorCode.NOT_FOUND) { service.vote(gatheringId, other, MEMBER, candidate) }
        assertError(ErrorCode.NOT_FOUND) { service.cancelVote(gatheringId, other, MEMBER, candidate) }
        assertError(ErrorCode.NOT_FOUND) { service.removeCandidate(gatheringId, other, OWNER, candidate) }
        assertError(ErrorCode.NOT_FOUND) { service.confirm(gatheringId, other, OWNER, candidate) }
    }

    @Test
    fun `다른 모임의 약속은 찾을 수 없다`() {
        val candidate = propose("19:00")
        val other = createGathering()

        assertError(ErrorCode.NOT_FOUND) { service.get(other, meetupId, MEMBER) }
        assertError(ErrorCode.NOT_FOUND) { service.propose(other, meetupId, MEMBER, slot(startTime = null)) }
        assertError(ErrorCode.NOT_FOUND) { service.vote(other, meetupId, MEMBER, candidate) }
        assertError(ErrorCode.NOT_FOUND) { service.cancelVote(other, meetupId, MEMBER, candidate) }
        assertError(ErrorCode.NOT_FOUND) { service.removeCandidate(other, meetupId, OWNER, candidate) }
        assertError(ErrorCode.NOT_FOUND) { service.confirm(other, meetupId, OWNER, candidate) }
        assertError(ErrorCode.NOT_FOUND) { service.cancelConfirmation(other, meetupId, OWNER) }
    }

    private fun serviceAt(now: String) =
        ScheduleService(access, meetups, schedules, Clock.fixed(Instant.parse(now), ZoneOffset.UTC))

    private fun createGathering(): Long {
        val gathering = gatheringService.create(OWNER, "주말 등산", null).gathering
        listOf(MEMBER, OTHER).forEach { gatheringService.join(gathering.inviteCode, it) }
        return requireNotNull(gathering.id)
    }

    private fun createMeetup(): Long = requireNotNull(meetupService.create(gatheringId, MEMBER, "1월 산행").meetup.id)

    private fun propose(
        time: String,
        meetupId: Long = this.meetupId,
    ): Long =
        service
            .propose(gatheringId, meetupId, MEMBER, slot(startTime = time))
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
