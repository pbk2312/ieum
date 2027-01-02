package com.ieum.planning.adapter.output.persistence.schedule

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface ScheduleVoteJpaRepository : JpaRepository<ScheduleVoteJpaEntity, Long> {
    fun existsByCandidateIdAndMemberId(
        candidateId: Long,
        memberId: Long,
    ): Boolean

    @Query("SELECT v FROM ScheduleVoteJpaEntity v WHERE v.candidateId IN ($CANDIDATE_IDS) ORDER BY v.id")
    fun findAllByGatheringId(gatheringId: Long): List<ScheduleVoteJpaEntity>

    @Modifying
    @Query("DELETE FROM ScheduleVoteJpaEntity v WHERE v.candidateId = :candidateId AND v.memberId = :memberId")
    fun deleteVote(
        candidateId: Long,
        memberId: Long,
    )

    @Modifying
    @Query("DELETE FROM ScheduleVoteJpaEntity v WHERE v.candidateId = :candidateId")
    fun deleteVotesOfCandidate(candidateId: Long)

    @Modifying
    @Query("DELETE FROM ScheduleVoteJpaEntity v WHERE v.memberId = :memberId AND v.candidateId IN ($CANDIDATE_IDS)")
    fun deleteVotesOfMember(
        gatheringId: Long,
        memberId: Long,
    )

    @Modifying
    @Query("DELETE FROM ScheduleVoteJpaEntity v WHERE v.candidateId IN ($CANDIDATE_IDS)")
    fun deleteVotesOfGathering(gatheringId: Long)

    companion object {
        private const val CANDIDATE_IDS =
            "SELECT c.id FROM ScheduleCandidateJpaEntity c WHERE c.gatheringId = :gatheringId"
    }
}
