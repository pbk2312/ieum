package com.ieum.planning.application.service

import com.ieum.planning.application.port.output.GatheringRepository
import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import com.ieum.planning.domain.gathering.Gathering
import com.ieum.planning.domain.gathering.InviteCode
import com.ieum.planning.fixture.FakeGatheringParticipantRepository
import com.ieum.planning.fixture.FakeGatheringRepository
import com.ieum.planning.fixture.FakeMeetupRepository
import com.ieum.planning.fixture.FakePlaceRepository
import com.ieum.planning.fixture.FakeScheduleRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class GatheringServiceTest {
    private val participants = FakeGatheringParticipantRepository()
    private val gatherings = FakeGatheringRepository(participants)
    private val clock = Clock.fixed(Instant.parse("2026-12-29T00:00:00.123456789Z"), ZoneOffset.UTC)
    private val meetups = FakeMeetupRepository()
    private val schedules = FakeScheduleRepository(meetups)
    private val places = FakePlaceRepository(meetups)
    private val service = serviceWith(gatherings)

    @Test
    fun `모임을 만들면 모임장이 첫 참여자가 된다`() {
        val detail = service.create(OWNER, "주말 등산", "북한산")

        assertThat(detail.gathering.ownerId).isEqualTo(OWNER)
        assertThat(detail.participants.map { it.memberId }).containsExactly(OWNER)
        assertThat(detail.gathering.createdAt).isEqualTo(Instant.parse("2026-12-29T00:00:00.123456Z"))
    }

    @Test
    fun `내가 참여한 모임만 최신순으로 인원수와 함께 조회한다`() {
        val first = create()
        val second = create()
        create(owner = STRANGER)
        service.join(second.inviteCode, MEMBER)

        val mine = service.getMine(OWNER)

        assertThat(mine.map { it.gathering.id }).containsExactly(second.id, first.id)
        assertThat(mine.map { it.participantCount }).containsExactly(2, 1)
    }

    @Test
    fun `참여한 모임이 없으면 빈 목록이다`() {
        assertThat(service.getMine(OWNER)).isEmpty()
    }

    @Test
    fun `초대 코드로 참여한다`() {
        val gathering = create()

        val detail = service.join(gathering.inviteCode, MEMBER)

        assertThat(detail.participants.map { it.memberId }).containsExactly(OWNER, MEMBER)
    }

    @Test
    fun `이미 참여했으면 정원이 찼어도 현재 상태를 반환한다`() {
        val gathering = create()
        fill(gathering)

        val detail = service.join(gathering.inviteCode, OWNER)

        assertThat(detail.participants).hasSize(Gathering.MAX_PARTICIPANTS)
    }

    @Test
    fun `정원이 차면 참여할 수 없다`() {
        val gathering = create()
        fill(gathering)

        assertError(ErrorCode.CONFLICT) { service.join(gathering.inviteCode, STRANGER) }
    }

    @Test
    fun `미리보기는 인원과 참여 여부를 알려 준다`() {
        val gathering = create()

        val forStranger = service.preview(gathering.inviteCode, STRANGER)

        assertThat(forStranger.gathering.name).isEqualTo(gathering.name)
        assertThat(forStranger.participantCount).isEqualTo(1)
        assertThat(forStranger.joined).isFalse()
        assertThat(service.preview(gathering.inviteCode, OWNER).joined).isTrue()
    }

    @Test
    fun `재발급하면 이전 코드로 볼 수도 참여할 수도 없다`() {
        val gathering = create()

        val newCode = service.reissueInviteCode(gathering.requiredId(), OWNER)

        assertError(ErrorCode.NOT_FOUND) { service.preview(gathering.inviteCode, STRANGER) }
        assertError(ErrorCode.NOT_FOUND) { service.join(gathering.inviteCode, STRANGER) }
        assertThat(service.join(newCode, STRANGER).participants).hasSize(2)
    }

    @Test
    fun `코드로 모임을 찾은 직후 재발급되면 이전 코드로 참여할 수 없다`() {
        val gathering = create()
        val reissuedAfterLookup =
            object : GatheringRepository by gatherings {
                override fun findIdByInviteCode(inviteCode: InviteCode): Long? =
                    gatherings.findIdByInviteCode(inviteCode).also {
                        service.reissueInviteCode(requireNotNull(it), OWNER)
                    }
            }
        val racingService = serviceWith(reissuedAfterLookup)

        assertError(ErrorCode.NOT_FOUND) { racingService.join(gathering.inviteCode, STRANGER) }
        assertThat(participants.count(gathering.requiredId())).isEqualTo(1)
    }

    @Test
    fun `참여자를 내보내면 초대 코드도 바뀐다`() {
        val gathering = create()
        service.join(gathering.inviteCode, MEMBER)

        service.removeParticipant(gathering.requiredId(), OWNER, MEMBER)

        val detail = service.getDetail(gathering.requiredId(), OWNER)
        assertThat(detail.participants.map { it.memberId }).containsExactly(OWNER)
        assertThat(detail.gathering.inviteCode).isNotEqualTo(gathering.inviteCode)
        assertError(ErrorCode.NOT_FOUND) { service.join(gathering.inviteCode, MEMBER) }
    }

    @Test
    fun `모임장 자신과 참여하지 않은 회원은 내보낼 수 없다`() {
        val gathering = create()

        assertError(ErrorCode.CONFLICT) { service.removeParticipant(gathering.requiredId(), OWNER, OWNER) }
        assertError(ErrorCode.NOT_FOUND) { service.removeParticipant(gathering.requiredId(), OWNER, STRANGER) }
        assertThat(service.getDetail(gathering.requiredId(), OWNER).gathering.inviteCode)
            .isEqualTo(gathering.inviteCode)
    }

    @Test
    fun `참여자는 나갈 수 있고 모임장은 나갈 수 없다`() {
        val gathering = create()
        service.join(gathering.inviteCode, MEMBER)

        service.leave(gathering.requiredId(), MEMBER)

        assertThat(service.getMine(MEMBER)).isEmpty()
        assertError(ErrorCode.CONFLICT) { service.leave(gathering.requiredId(), OWNER) }
    }

    @Test
    fun `모임 정보를 바꾼다`() {
        val gathering = create()

        service.changeDetails(gathering.requiredId(), OWNER, "새 이름", null)

        assertThat(service.getDetail(gathering.requiredId(), OWNER).gathering.name).isEqualTo("새 이름")
    }

    @Test
    fun `모임을 지우면 참여자도 지운다`() {
        val gathering = create()
        service.join(gathering.inviteCode, MEMBER)

        service.delete(gathering.requiredId(), OWNER)

        assertThat(participants.count(gathering.requiredId())).isZero()
        assertError(ErrorCode.NOT_FOUND) { service.getDetail(gathering.requiredId(), OWNER) }
    }

    @Test
    fun `모임장이 아닌 참여자의 관리 요청은 FORBIDDEN 이다`() {
        val gathering = create()
        service.join(gathering.inviteCode, MEMBER)

        managementRequests(gathering.requiredId(), MEMBER).forEach { assertError(ErrorCode.FORBIDDEN, it) }
    }

    @Test
    fun `참여하지 않은 회원에게는 모임이 없는 것처럼 답한다`() {
        val id = create().requiredId()

        val requests =
            managementRequests(id, STRANGER) +
                listOf({ service.getDetail(id, STRANGER) }, { service.leave(id, STRANGER) })
        val missing = assertThrows<BusinessException> { service.getDetail(-1, STRANGER) }

        requests.forEach { request ->
            val exception = assertThrows<BusinessException> { request() }
            assertThat(exception.errorCode).isEqualTo(ErrorCode.NOT_FOUND)
            assertThat(exception.message).isEqualTo(missing.message)
        }
    }

    private fun managementRequests(
        id: Long,
        memberId: Long,
    ): List<() -> Any> =
        listOf(
            { service.changeDetails(id, memberId, "새 이름", null) },
            { service.reissueInviteCode(id, memberId) },
            { service.removeParticipant(id, memberId, OWNER) },
            { service.delete(id, memberId) },
        )

    private fun serviceWith(gatherings: GatheringRepository) =
        GatheringService(
            gatherings,
            participants,
            meetups,
            schedules,
            places,
            GatheringAccess(gatherings, participants),
            clock,
        )

    private fun create(owner: Long = OWNER): Gathering = service.create(owner, "주말 등산", null).gathering

    private fun fill(gathering: Gathering) {
        repeat(Gathering.MAX_PARTICIPANTS - 1) { service.join(gathering.inviteCode, 100L + it) }
    }

    private fun Gathering.requiredId(): Long = requireNotNull(id)

    private fun assertError(
        expected: ErrorCode,
        block: () -> Any,
    ) {
        assertThat(assertThrows<BusinessException> { block() }.errorCode).isEqualTo(expected)
    }

    private companion object {
        const val OWNER = 1L
        const val MEMBER = 2L
        const val STRANGER = 3L
    }
}
