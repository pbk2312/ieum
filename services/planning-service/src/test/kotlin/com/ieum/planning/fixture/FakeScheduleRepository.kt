package com.ieum.planning.fixture

import com.ieum.planning.application.port.output.ScheduleRepository
import com.ieum.planning.domain.schedule.Schedule
import com.ieum.planning.domain.schedule.ScheduleCandidate
import java.time.Instant

class FakeScheduleRepository : ScheduleRepository {
    private val candidates = linkedMapOf<Long, ScheduleCandidate>()
    private var lastId = 0L

    override fun find(gatheringId: Long): Schedule =
        Schedule(candidates.values.filter { it.gatheringId == gatheringId })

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
    ) = find(gatheringId).candidates.forEach { removeVote(requireNotNull(it.id), memberId) }

    override fun changeConfirmation(
        candidateId: Long,
        confirmedAt: Instant?,
    ) = change(candidateId) { it.copy(confirmedAt = confirmedAt) }

    override fun removeAll(gatheringId: Long) {
        candidates.values.removeIf { it.gatheringId == gatheringId }
    }

    private fun change(
        candidateId: Long,
        block: (ScheduleCandidate) -> ScheduleCandidate,
    ) {
        candidates[candidateId] = block(candidates.getValue(candidateId))
    }
}
