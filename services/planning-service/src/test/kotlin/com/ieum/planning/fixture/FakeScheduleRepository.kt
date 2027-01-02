package com.ieum.planning.fixture

import com.ieum.planning.application.port.output.ScheduleRepository
import com.ieum.planning.domain.schedule.Schedule
import com.ieum.planning.domain.schedule.ScheduleCandidate
import com.ieum.planning.domain.schedule.ScheduleSlot
import java.time.Instant

class FakeScheduleRepository(
    private val meetups: FakeMeetupRepository,
) : ScheduleRepository {
    private val candidates = linkedMapOf<Long, ScheduleCandidate>()
    private var lastId = 0L

    override fun find(meetupId: Long): Schedule = Schedule(candidates.values.filter { it.meetupId == meetupId })

    override fun countCandidates(meetupIds: Collection<Long>): Map<Long, Int> =
        candidates.values
            .filter { it.meetupId in meetupIds }
            .groupingBy { it.meetupId }
            .eachCount()

    override fun findConfirmedSlots(meetupIds: Collection<Long>): Map<Long, ScheduleSlot> =
        candidates.values
            .filter { it.meetupId in meetupIds && it.confirmedAt != null }
            .associate { it.meetupId to it.slot }

    override fun addCandidate(candidate: ScheduleCandidate): ScheduleCandidate {
        val saved = candidate.copy(id = ++lastId)
        candidates[lastId] = saved
        return saved
    }

    override fun removeCandidate(candidateId: Long) {
        candidates.remove(candidateId)
    }

    override fun addVote(
        candidateId: Long,
        memberId: Long,
        now: Instant,
    ) = change(candidateId) { it.copy(voterIds = (it.voterIds + memberId).distinct()) }

    override fun removeVote(
        candidateId: Long,
        memberId: Long,
    ) = change(candidateId) { it.copy(voterIds = it.voterIds - memberId) }

    override fun removeVotes(
        gatheringId: Long,
        memberId: Long,
    ) = meetupIds(gatheringId)
        .flatMap { find(it).candidates }
        .forEach { removeVote(requireNotNull(it.id), memberId) }

    override fun changeConfirmation(
        candidateId: Long,
        confirmedAt: Instant?,
    ) = change(candidateId) { it.copy(confirmedAt = confirmedAt) }

    override fun removeByMeetup(meetupId: Long) {
        candidates.values.removeIf { it.meetupId == meetupId }
    }

    override fun removeAll(gatheringId: Long) = meetupIds(gatheringId).forEach(::removeByMeetup)

    private fun meetupIds(gatheringId: Long): List<Long> = meetups.findAll(gatheringId).mapNotNull { it.id }

    private fun change(
        candidateId: Long,
        block: (ScheduleCandidate) -> ScheduleCandidate,
    ) {
        candidates[candidateId] = block(candidates.getValue(candidateId))
    }
}
