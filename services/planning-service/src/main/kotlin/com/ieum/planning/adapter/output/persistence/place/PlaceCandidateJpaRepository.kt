package com.ieum.planning.adapter.output.persistence.place

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface PlaceCandidateJpaRepository : JpaRepository<PlaceCandidateJpaEntity, Long> {
    fun findAllByMeetupId(meetupId: Long): List<PlaceCandidateJpaEntity>

    fun findAllByMeetupIdInAndConfirmedAtIsNotNull(meetupIds: Collection<Long>): List<PlaceCandidateJpaEntity>

    @Modifying
    @Query("DELETE FROM PlaceCandidateJpaEntity c WHERE c.id = :id")
    fun deleteCandidate(id: Long)

    @Modifying
    @Query("DELETE FROM PlaceCandidateJpaEntity c WHERE c.meetupId = :meetupId")
    fun deleteCandidatesOfMeetup(meetupId: Long)

    @Modifying
    @Query(
        """
        DELETE FROM PlaceCandidateJpaEntity c
        WHERE c.meetupId IN (SELECT m.id FROM MeetupJpaEntity m WHERE m.gatheringId = :gatheringId)
        """,
    )
    fun deleteCandidatesOfGathering(gatheringId: Long)
}
