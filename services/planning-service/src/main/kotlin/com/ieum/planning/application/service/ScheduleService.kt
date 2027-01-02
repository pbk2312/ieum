package com.ieum.planning.application.service

import com.ieum.planning.application.port.input.ScheduleUseCase
import com.ieum.planning.application.port.output.MeetupRepository
import com.ieum.planning.application.port.output.ScheduleRepository
import com.ieum.planning.domain.schedule.Schedule
import com.ieum.planning.domain.schedule.ScheduleSlot
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Service
class ScheduleService(
    private val gatheringAccess: GatheringAccess,
    private val meetupRepository: MeetupRepository,
    private val scheduleRepository: ScheduleRepository,
    private val clock: Clock,
) : ScheduleUseCase {
    @Transactional(readOnly = true)
    override fun get(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
    ): Schedule {
        gatheringAccess.requireParticipant(gatheringId, memberId)
        meetupRepository.getOrThrow(gatheringId, meetupId)
        return scheduleRepository.find(meetupId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun propose(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        slot: ScheduleSlot,
    ): Schedule {
        gatheringAccess.lockAsParticipant(gatheringId, memberId)
        meetupRepository.getOrThrow(gatheringId, meetupId)
        val candidate = scheduleRepository.find(meetupId).propose(meetupId, slot, memberId, today(), now())
        scheduleRepository.addCandidate(candidate)
        return scheduleRepository.find(meetupId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun removeCandidate(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): Schedule {
        val gathering = gatheringAccess.lockAsParticipant(gatheringId, memberId)
        meetupRepository.getOrThrow(gatheringId, meetupId)
        scheduleRepository.find(meetupId).requireCanRemove(candidateId, memberId, gathering.isOwner(memberId))
        scheduleRepository.removeCandidate(candidateId)
        return scheduleRepository.find(meetupId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun vote(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): Schedule {
        gatheringAccess.lockAsParticipant(gatheringId, memberId)
        meetupRepository.getOrThrow(gatheringId, meetupId)
        scheduleRepository.find(meetupId).requireCanVote(candidateId)
        scheduleRepository.addVote(candidateId, memberId, now())
        return scheduleRepository.find(meetupId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun cancelVote(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): Schedule {
        gatheringAccess.lockAsParticipant(gatheringId, memberId)
        meetupRepository.getOrThrow(gatheringId, meetupId)
        scheduleRepository.find(meetupId).requireCanVote(candidateId)
        scheduleRepository.removeVote(candidateId, memberId)
        return scheduleRepository.find(meetupId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun confirm(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        candidateId: Long,
    ): Schedule {
        gatheringAccess.lockAsOwner(gatheringId, memberId)
        meetupRepository.getOrThrow(gatheringId, meetupId)
        val schedule = scheduleRepository.find(meetupId)
        schedule.requireCanConfirm(candidateId, today())
        if (schedule.confirmed != null) return schedule
        scheduleRepository.changeConfirmation(candidateId, now())
        return scheduleRepository.find(meetupId)
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun cancelConfirmation(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
    ): Schedule {
        gatheringAccess.lockAsOwner(gatheringId, memberId)
        meetupRepository.getOrThrow(gatheringId, meetupId)
        val schedule = scheduleRepository.find(meetupId)
        val confirmedId = schedule.confirmed?.id ?: return schedule
        scheduleRepository.changeConfirmation(confirmedId, null)
        return scheduleRepository.find(meetupId)
    }

    private fun today(): LocalDate = LocalDate.now(clock.withZone(SEOUL))

    // DB 의 DATETIME(6) 과 정밀도를 맞춘다
    private fun now(): Instant = clock.instant().truncatedTo(ChronoUnit.MICROS)

    private companion object {
        val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")
    }
}
