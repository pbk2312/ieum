package com.ieum.planning.adapter.output.persistence.schedule

import com.ieum.planning.application.port.output.ScheduleRepository
import com.ieum.planning.domain.schedule.Schedule
import com.ieum.planning.domain.schedule.ScheduleCandidate
import com.ieum.planning.domain.schedule.ScheduleSlot
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository
import java.time.Instant

@Repository
class SchedulePersistenceAdapter(
    private val candidateRepository: ScheduleCandidateJpaRepository,
    private val voteRepository: ScheduleVoteJpaRepository,
) : ScheduleRepository {
    override fun find(meetupId: Long): Schedule {
        val voterIds = voteRepository.findAllByMeetupId(meetupId).groupBy({ it.candidateId }, { it.memberId })
        return Schedule(
            candidateRepository.findAllByMeetupId(meetupId).map { it.toDomain(voterIds[it.id].orEmpty()) },
        )
    }

    override fun countCandidates(meetupIds: Collection<Long>): Map<Long, Int> =
        if (meetupIds.isEmpty()) {
            emptyMap()
        } else {
            candidateRepository.countByMeetupIds(meetupIds).associate { it.meetupId to it.candidateCount.toInt() }
        }

    override fun findConfirmedSlots(meetupIds: Collection<Long>): Map<Long, ScheduleSlot> =
        if (meetupIds.isEmpty()) {
            emptyMap()
        } else {
            candidateRepository
                .findAllByMeetupIdInAndConfirmedAtIsNotNull(meetupIds)
                .associate { it.meetupId to ScheduleSlot(it.eventDate, it.startTime) }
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

    override fun removeByMeetup(meetupId: Long) {
        voteRepository.deleteVotesOfMeetup(meetupId)
        candidateRepository.deleteCandidatesOfMeetup(meetupId)
    }

    override fun removeAll(gatheringId: Long) {
        voteRepository.deleteVotesOfGathering(gatheringId)
        candidateRepository.deleteCandidatesOfGathering(gatheringId)
    }
}
