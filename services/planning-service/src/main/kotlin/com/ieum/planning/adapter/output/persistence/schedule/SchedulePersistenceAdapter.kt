package com.ieum.planning.adapter.output.persistence.schedule

import com.ieum.planning.application.port.output.ScheduleRepository
import com.ieum.planning.domain.schedule.Schedule
import com.ieum.planning.domain.schedule.ScheduleCandidate
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository
import java.time.Instant

@Repository
class SchedulePersistenceAdapter(
    private val candidateRepository: ScheduleCandidateJpaRepository,
    private val voteRepository: ScheduleVoteJpaRepository,
) : ScheduleRepository {
    override fun find(gatheringId: Long): Schedule {
        val voterIds =
            voteRepository.findAllByGatheringId(gatheringId).groupBy({ it.candidateId }, { it.memberId })
        return Schedule(
            candidateRepository.findAllByGatheringId(gatheringId).map { it.toDomain(voterIds[it.id].orEmpty()) },
        )
    }

    override fun addCandidate(candidate: ScheduleCandidate): ScheduleCandidate =
        candidateRepository.saveAndFlush(ScheduleCandidateJpaEntity.from(candidate)).toDomain(candidate.voterIds)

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
            voteRepository.saveAndFlush(ScheduleVoteJpaEntity(candidateId, memberId, now))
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

    override fun removeAll(gatheringId: Long) {
        voteRepository.deleteVotesOfGathering(gatheringId)
        candidateRepository.deleteCandidates(gatheringId)
    }
}
