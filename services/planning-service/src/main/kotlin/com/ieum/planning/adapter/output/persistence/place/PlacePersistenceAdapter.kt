package com.ieum.planning.adapter.output.persistence.place

import com.ieum.planning.application.port.output.PlaceRepository
import com.ieum.planning.domain.place.PlaceCandidate
import com.ieum.planning.domain.place.PlaceVote
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository
import java.time.Instant

@Repository
class PlacePersistenceAdapter(
    private val candidateRepository: PlaceCandidateJpaRepository,
    private val voteRepository: PlaceVoteJpaRepository,
) : PlaceRepository {
    override fun find(meetupId: Long): PlaceVote {
        val voterIds = voteRepository.findAllByMeetupId(meetupId).groupBy({ it.candidateId }, { it.memberId })
        return PlaceVote(
            candidateRepository.findAllByMeetupId(meetupId).map { it.toDomain(voterIds[it.id].orEmpty()) },
        )
    }

    override fun findConfirmedNames(meetupIds: Collection<Long>): Map<Long, String> =
        if (meetupIds.isEmpty()) {
            emptyMap()
        } else {
            candidateRepository
                .findAllByMeetupIdInAndConfirmedAtIsNotNull(meetupIds)
                .associate { it.meetupId to it.name }
        }

    override fun addCandidate(candidate: PlaceCandidate): PlaceCandidate =
        candidateRepository.saveAndFlush(PlaceCandidateJpaEntity.from(candidate)).toDomain(candidate.voterIds)

    override fun removeCandidate(candidateId: Long) {
        voteRepository.deleteVotesOfCandidate(candidateId)
        candidateRepository.deleteCandidate(candidateId)
    }

    override fun addVote(
        candidateId: Long,
        memberId: Long,
        now: Instant,
    ) {
        if (!voteRepository.existsByCandidateIdAndMemberId(candidateId, memberId)) {
            voteRepository.saveAndFlush(PlaceVoteJpaEntity(candidateId, memberId, now))
        }
    }

    override fun removeVote(
        candidateId: Long,
        memberId: Long,
    ) = voteRepository.deleteVote(candidateId, memberId)

    override fun removeVotes(
        gatheringId: Long,
        memberId: Long,
    ) = voteRepository.deleteVotesOfMember(gatheringId, memberId)

    override fun changeConfirmation(
        candidateId: Long,
        confirmedAt: Instant?,
    ) {
        val entity =
            checkNotNull(candidateRepository.findByIdOrNull(candidateId)) { "저장된 적 없는 후보 ID 입니다: $candidateId" }
        entity.changeConfirmation(confirmedAt)
        candidateRepository.saveAndFlush(entity)
    }

    override fun removeByMeetup(meetupId: Long) {
        voteRepository.deleteVotesOfMeetup(meetupId)
        candidateRepository.deleteCandidatesOfMeetup(meetupId)
    }

    override fun removeAll(gatheringId: Long) {
        voteRepository.deleteVotesOfGathering(gatheringId)
        candidateRepository.deleteCandidatesOfGathering(gatheringId)
    }
}
