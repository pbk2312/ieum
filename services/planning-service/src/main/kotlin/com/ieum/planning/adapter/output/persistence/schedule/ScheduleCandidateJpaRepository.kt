package com.ieum.planning.adapter.output.persistence.schedule

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface ScheduleCandidateJpaRepository : JpaRepository<ScheduleCandidateJpaEntity, Long> {
    fun findAllByMeetupId(meetupId: Long): List<ScheduleCandidateJpaEntity>

    fun findAllByMeetupIdInAndConfirmedAtIsNotNull(meetupIds: Collection<Long>): List<ScheduleCandidateJpaEntity>

    @Query(
        """
        SELECT c.meetupId AS meetupId, COUNT(c) AS candidateCount
        FROM ScheduleCandidateJpaEntity c
        WHERE c.meetupId IN :meetupIds
        GROUP BY c.meetupId
        """,
    )
    fun countByMeetupIds(meetupIds: Collection<Long>): List<CandidateCount>

    @Modifying
    @Query("DELETE FROM ScheduleCandidateJpaEntity c WHERE c.id = :id")
    fun deleteCandidate(id: Long)

    @Modifying
    @Query("DELETE FROM ScheduleCandidateJpaEntity c WHERE c.meetupId = :meetupId")
    fun deleteCandidatesOfMeetup(meetupId: Long)

    @Modifying
    @Query(
        """
        DELETE FROM ScheduleCandidateJpaEntity c
        WHERE c.meetupId IN (SELECT m.id FROM MeetupJpaEntity m WHERE m.gatheringId = :gatheringId)
        """,
    )
    fun deleteCandidatesOfGathering(gatheringId: Long)

    interface CandidateCount {
        val meetupId: Long
        val candidateCount: Long
    }
}
