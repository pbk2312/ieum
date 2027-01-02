package com.ieum.planning.application.service

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import com.ieum.planning.domain.meetup.Meetup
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
import java.time.ZoneOffset

class MeetupServiceTest {
    private val participants = FakeGatheringParticipantRepository()
    private val gatherings = FakeGatheringRepository(participants)
    private val meetups = FakeMeetupRepository()
    private val schedules = FakeScheduleRepository(meetups)
    private val places = FakePlaceRepository(meetups)
    private val access = GatheringAccess(gatherings, participants)
    private val clock = Clock.fixed(Instant.parse("2027-01-02T00:00:00Z"), ZoneOffset.UTC)
    private val gatheringService =
        GatheringService(gatherings, participants, meetups, schedules, places, access, clock)
    private val scheduleService = ScheduleService(access, meetups, schedules, clock)
    private val service = MeetupService(access, meetups, schedules, places, clock)
    private val gatheringId = createGathering()

    @Test
    fun `참여자가 만든 약속을 확정된 일정과 함께 최신순으로 반환한다`() {
        val first = create("1월 산행")
        val second = create("2월 산행", OWNER)
        val candidate = propose(first)
        scheduleService.confirm(gatheringId, first, OWNER, candidate)

        val summaries = service.getAll(gatheringId, OTHER)

        assertThat(summaries.map { it.meetup.id }).containsExactly(second, first)
        assertThat(summaries.map { it.meetup.creatorId }).containsExactly(OWNER, MEMBER)
        assertThat(summaries.map { it.confirmedSlot }).containsExactly(null, slot())
        assertThat(summaries.map { it.candidateCount }).containsExactly(0, 1)
    }

    @Test
    fun `약속은 모임마다 100개까지 만들 수 있다`() {
        repeat(Meetup.MAX_PER_GATHERING) { create("산행 $it") }

        assertError(ErrorCode.CONFLICT) { create("산행") }
        service.create(createGathering(), MEMBER, "산행")
    }

    @Test
    fun `이름 변경과 삭제는 만든 사람과 모임장만 할 수 있다`() {
        val id = create("1월 산행")

        assertError(ErrorCode.FORBIDDEN) { service.rename(gatheringId, id, OTHER, "2월 산행") }
        assertError(ErrorCode.FORBIDDEN) { service.delete(gatheringId, id, OTHER) }
        assertThat(service.rename(gatheringId, id, MEMBER, " 2월 산행 ").meetup.name).isEqualTo("2월 산행")
        service.rename(gatheringId, id, OWNER, "3월 산행")
        assertThat(
            service
                .getAll(gatheringId, MEMBER)
                .single()
                .meetup.name,
        ).isEqualTo("3월 산행")
        service.delete(gatheringId, id, OWNER)
        assertThat(service.getAll(gatheringId, MEMBER)).isEmpty()
    }

    @Test
    fun `일정이 확정된 약속은 확정을 취소해야 삭제할 수 있다`() {
        val id = create("1월 산행")
        val kept = create("2월 산행")
        propose(kept)
        scheduleService.confirm(gatheringId, id, OWNER, propose(id))

        assertError(ErrorCode.CONFLICT) { service.delete(gatheringId, id, MEMBER) }
        assertError(ErrorCode.CONFLICT) { service.delete(gatheringId, id, OWNER) }
        assertThat(service.rename(gatheringId, id, MEMBER, "새해 산행").confirmedSlot).isEqualTo(slot())

        scheduleService.cancelConfirmation(gatheringId, id, OWNER)
        service.delete(gatheringId, id, MEMBER)
        assertThat(schedules.find(id).candidates).isEmpty()
        assertThat(schedules.find(kept).candidates).hasSize(1)
    }

    @Test
    fun `만든 사람이 나가도 약속은 남고 모임장이 관리한다`() {
        val id = create("1월 산행")

        gatheringService.leave(gatheringId, MEMBER)

        assertError(ErrorCode.NOT_FOUND) { service.rename(gatheringId, id, MEMBER, "2월 산행") }
        assertThat(service.rename(gatheringId, id, OWNER, "2월 산행").meetup.creatorId).isEqualTo(MEMBER)
    }

    @Test
    fun `다른 모임의 약속은 찾을 수 없다`() {
        val id = create("1월 산행")
        val other = createGathering()

        assertError(ErrorCode.NOT_FOUND) { service.rename(other, id, OWNER, "2월 산행") }
        assertError(ErrorCode.NOT_FOUND) { service.delete(other, id, OWNER) }
        assertThat(service.getAll(other, OWNER)).isEmpty()
    }

    private fun createGathering(): Long {
        val gathering = gatheringService.create(OWNER, "주말 등산", null).gathering
        listOf(MEMBER, OTHER).forEach { gatheringService.join(gathering.inviteCode, it) }
        return requireNotNull(gathering.id)
    }

    private fun create(
        name: String,
        memberId: Long = MEMBER,
    ): Long = requireNotNull(service.create(gatheringId, memberId, name).meetup.id)

    private fun propose(meetupId: Long): Long =
        requireNotNull(
            scheduleService
                .propose(gatheringId, meetupId, MEMBER, slot())
                .candidates
                .single()
                .id,
        )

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
