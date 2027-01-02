package com.ieum.planning.fixture

import com.ieum.planning.application.port.output.PlaceRepository
import com.ieum.planning.domain.place.PlaceCandidate
import com.ieum.planning.domain.place.PlaceVote
import java.time.Instant

class FakePlaceRepository(
    private val meetups: FakeMeetupRepository,
) : PlaceRepository {
    private val candidates = linkedMapOf<Long, PlaceCandidate>()
    private var lastId = 0L

    override fun find(meetupId: Long): PlaceVote = PlaceVote(candidates.values.filter { it.meetupId == meetupId })

    override fun findConfirmedNames(meetupIds: Collection<Long>): Map<Long, String> =
        candidates.values
            .filter { it.meetupId in meetupIds && it.confirmedAt != null }
            .associate { it.meetupId to it.place.name }

    override fun addCandidate(candidate: PlaceCandidate): PlaceCandidate {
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
        block: (PlaceCandidate) -> PlaceCandidate,
    ) {
        candidates[candidateId] = block(candidates.getValue(candidateId))
    }
}
