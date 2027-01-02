package com.ieum.planning.application.service

import com.ieum.planning.application.port.input.CreateGatheringUseCase
import com.ieum.planning.application.port.input.GatheringDetail
import com.ieum.planning.application.port.input.GatheringInvitePreview
import com.ieum.planning.application.port.input.GatheringSummary
import com.ieum.planning.application.port.input.GetGatheringUseCase
import com.ieum.planning.application.port.input.JoinGatheringUseCase
import com.ieum.planning.application.port.input.ManageGatheringUseCase
import com.ieum.planning.application.port.output.GatheringParticipantRepository
import com.ieum.planning.application.port.output.GatheringRepository
import com.ieum.planning.application.port.output.MeetupRepository
import com.ieum.planning.application.port.output.PlaceRepository
import com.ieum.planning.application.port.output.ScheduleRepository
import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import com.ieum.planning.domain.gathering.Gathering
import com.ieum.planning.domain.gathering.GatheringParticipant
import com.ieum.planning.domain.gathering.InviteCode
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * 기존 모임을 바꾸는 메서드는 모임을 ID 로 잠근 뒤 인원과 권한을 확인해야 한다.
 * MySQL 기본 격리 수준은 잠그기 전의 스냅샷을 읽으므로 READ_COMMITTED 를 쓴다.
 */
@Service
class GatheringService(
    private val gatheringRepository: GatheringRepository,
    private val participantRepository: GatheringParticipantRepository,
    private val meetupRepository: MeetupRepository,
    private val scheduleRepository: ScheduleRepository,
    private val placeRepository: PlaceRepository,
    private val gatheringAccess: GatheringAccess,
    private val clock: Clock,
) : CreateGatheringUseCase,
    GetGatheringUseCase,
    ManageGatheringUseCase,
    JoinGatheringUseCase {
    @Transactional
    override fun create(
        memberId: Long,
        name: String,
        description: String?,
    ): GatheringDetail {
        val now = now()
        val gathering = gatheringRepository.save(Gathering.create(name, description, memberId, now))
        participantRepository.add(GatheringParticipant(gathering.savedId(), memberId, now))
        return detailOf(gathering)
    }

    @Transactional(readOnly = true)
    override fun getMine(memberId: Long): List<GatheringSummary> {
        val gatherings = gatheringRepository.findAllByMemberId(memberId)
        val counts = participantRepository.countByGatheringIds(gatherings.map { it.savedId() })
        return gatherings.map { GatheringSummary(it, counts.getValue(it.savedId())) }
    }

    @Transactional(readOnly = true)
    override fun getDetail(
        gatheringId: Long,
        memberId: Long,
    ): GatheringDetail {
        val gathering = gatheringRepository.findById(gatheringId) ?: throw gatheringAccess.gatheringNotFound()
        gatheringAccess.requireParticipant(gatheringId, memberId)
        return detailOf(gathering)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun changeDetails(
        gatheringId: Long,
        memberId: Long,
        name: String?,
        description: String?,
    ): GatheringDetail {
        val gathering = gatheringAccess.lockAsOwner(gatheringId, memberId)
        gathering.changeDetails(name, description, now())
        return detailOf(gatheringRepository.save(gathering))
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun delete(
        gatheringId: Long,
        memberId: Long,
    ) {
        gatheringAccess.lockAsOwner(gatheringId, memberId)
        scheduleRepository.removeAll(gatheringId)
        placeRepository.removeAll(gatheringId)
        meetupRepository.removeAll(gatheringId)
        participantRepository.removeAll(gatheringId)
        gatheringRepository.delete(gatheringId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun reissueInviteCode(
        gatheringId: Long,
        memberId: Long,
    ): InviteCode {
        val gathering = gatheringAccess.lockAsOwner(gatheringId, memberId)
        gathering.reissueInviteCode(now())
        return gatheringRepository.save(gathering).inviteCode
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun removeParticipant(
        gatheringId: Long,
        memberId: Long,
        targetMemberId: Long,
    ) {
        val gathering = gatheringAccess.lockAsOwner(gatheringId, memberId)
        gathering.requireCanLeave(targetMemberId)
        if (!participantRepository.exists(gatheringId, targetMemberId)) {
            throw BusinessException(ErrorCode.NOT_FOUND, "참여자를 찾을 수 없습니다.")
        }
        scheduleRepository.removeVotes(gatheringId, targetMemberId)
        placeRepository.removeVotes(gatheringId, targetMemberId)
        participantRepository.remove(gatheringId, targetMemberId)
        gathering.reissueInviteCode(now())
        gatheringRepository.save(gathering)
    }

    @Transactional(readOnly = true)
    override fun preview(
        inviteCode: InviteCode,
        memberId: Long,
    ): GatheringInvitePreview {
        val gatheringId = gatheringRepository.findIdByInviteCode(inviteCode) ?: throw inviteNotFound()
        val gathering = gatheringRepository.findById(gatheringId) ?: throw inviteNotFound()
        return GatheringInvitePreview(
            gathering = gathering,
            participantCount = participantRepository.count(gatheringId),
            joined = participantRepository.exists(gatheringId, memberId),
        )
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun join(
        inviteCode: InviteCode,
        memberId: Long,
    ): GatheringDetail {
        // 코드로 바로 잠그면 코드 인덱스를 먼저 잠그게 되어 재발급과 교착 상태가 된다
        val gatheringId = gatheringRepository.findIdByInviteCode(inviteCode) ?: throw inviteNotFound()
        val gathering =
            gatheringRepository.findByIdForUpdate(gatheringId)?.takeIf { it.inviteCode == inviteCode }
                ?: throw inviteNotFound()
        if (!participantRepository.exists(gatheringId, memberId)) {
            gathering.requireCanJoin(participantRepository.count(gatheringId))
            participantRepository.add(GatheringParticipant(gatheringId, memberId, now()))
        }
        return detailOf(gathering)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun leave(
        gatheringId: Long,
        memberId: Long,
    ) {
        gatheringAccess.lockAsParticipant(gatheringId, memberId).requireCanLeave(memberId)
        scheduleRepository.removeVotes(gatheringId, memberId)
        placeRepository.removeVotes(gatheringId, memberId)
        participantRepository.remove(gatheringId, memberId)
    }

    private fun detailOf(gathering: Gathering): GatheringDetail =
        GatheringDetail(gathering, participantRepository.findAll(gathering.savedId()))

    private fun Gathering.savedId(): Long = requireNotNull(id) { "저장한 모임에 ID 가 없습니다." }

    private fun inviteNotFound() = BusinessException(ErrorCode.NOT_FOUND, "초대 링크가 올바르지 않거나 만료됐습니다.")

    // DB 의 DATETIME(6) 보다 정밀한 값을 쓰면 저장 직후의 응답과 다시 조회한 응답이 달라진다
    private fun now(): Instant = clock.instant().truncatedTo(ChronoUnit.MICROS)
}
