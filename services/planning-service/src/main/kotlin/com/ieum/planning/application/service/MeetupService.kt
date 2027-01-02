package com.ieum.planning.application.service

import com.ieum.planning.application.port.input.MeetupSummary
import com.ieum.planning.application.port.input.MeetupUseCase
import com.ieum.planning.application.port.output.MeetupRepository
import com.ieum.planning.application.port.output.PlaceRepository
import com.ieum.planning.application.port.output.ScheduleRepository
import com.ieum.planning.domain.meetup.Meetup
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit

@Service
class MeetupService(
    private val gatheringAccess: GatheringAccess,
    private val meetupRepository: MeetupRepository,
    private val scheduleRepository: ScheduleRepository,
    private val placeRepository: PlaceRepository,
    private val clock: Clock,
) : MeetupUseCase {
    @Transactional(readOnly = true)
    override fun getAll(
        gatheringId: Long,
        memberId: Long,
    ): List<MeetupSummary> {
        gatheringAccess.requireParticipant(gatheringId, memberId)
        return summarize(meetupRepository.findAll(gatheringId))
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun create(
        gatheringId: Long,
        memberId: Long,
        name: String,
    ): MeetupSummary {
        gatheringAccess.lockAsParticipant(gatheringId, memberId)
        val meetup = Meetup.create(gatheringId, name, memberId, meetupRepository.count(gatheringId), now())
        return summarize(listOf(meetupRepository.save(meetup))).single()
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun rename(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
        name: String,
    ): MeetupSummary {
        val meetup = lockAsManager(gatheringId, meetupId, memberId)
        meetup.rename(name)
        return summarize(listOf(meetupRepository.save(meetup))).single()
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    override fun delete(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
    ) {
        lockAsManager(gatheringId, meetupId, memberId)
        scheduleRepository.find(meetupId).requireOpen()
        placeRepository.find(meetupId).requireOpen()
        scheduleRepository.removeByMeetup(meetupId)
        placeRepository.removeByMeetup(meetupId)
        meetupRepository.delete(meetupId)
    }

    private fun lockAsManager(
        gatheringId: Long,
        meetupId: Long,
        memberId: Long,
    ): Meetup {
        val gathering = gatheringAccess.lockAsParticipant(gatheringId, memberId)
        val meetup = meetupRepository.getOrThrow(gatheringId, meetupId)
        meetup.requireCanManage(memberId, gathering.isOwner(memberId))
        return meetup
    }

    private fun summarize(meetups: List<Meetup>): List<MeetupSummary> {
        val ids = meetups.map { it.savedId() }
        val confirmedSlots = scheduleRepository.findConfirmedSlots(ids)
        val counts = scheduleRepository.countCandidates(ids)
        val placeNames = placeRepository.findConfirmedNames(ids)
        return meetups.map {
            val id = it.savedId()
            MeetupSummary(it, confirmedSlots[id], counts[id] ?: 0, placeNames[id])
        }
    }

    private fun Meetup.savedId(): Long = requireNotNull(id) { "저장한 약속에 ID 가 없습니다." }

    // DB 의 DATETIME(6) 과 정밀도를 맞춘다
    private fun now(): Instant = clock.instant().truncatedTo(ChronoUnit.MICROS)
}
