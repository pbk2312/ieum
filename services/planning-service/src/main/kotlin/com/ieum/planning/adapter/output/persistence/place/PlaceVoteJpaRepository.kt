package com.ieum.planning.adapter.output.persistence.place

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface PlaceVoteJpaRepository : JpaRepository<PlaceVoteJpaEntity, Long> {
    fun existsByCandidateIdAndMemberId(
        candidateId: Long,
        memberId: Long,
    ): Boolean

    @Query("SELECT v FROM PlaceVoteJpaEntity v WHERE v.candidateId IN ($MEETUP_CANDIDATES) ORDER BY v.id")
    fun findAllByMeetupId(meetupId: Long): List<PlaceVoteJpaEntity>

    @Modifying
    @Query("DELETE FROM PlaceVoteJpaEntity v WHERE v.candidateId = :candidateId AND v.memberId = :memberId")
    fun deleteVote(
        candidateId: Long,
        memberId: Long,
    )

    @Modifying
    @Query("DELETE FROM PlaceVoteJpaEntity v WHERE v.candidateId = :candidateId")
    fun deleteVotesOfCandidate(candidateId: Long)

    @Modifying
    @Query(
        "DELETE FROM PlaceVoteJpaEntity v " +
            "WHERE v.memberId = :memberId AND v.candidateId IN ($GATHERING_CANDIDATES)",
    )
    fun deleteVotesOfMember(
        gatheringId: Long,
        memberId: Long,
    )

    @Modifying
    @Query("DELETE FROM PlaceVoteJpaEntity v WHERE v.candidateId IN ($GATHERING_CANDIDATES)")
    fun deleteVotesOfGathering(gatheringId: Long)

    @Modifying
    @Query("DELETE FROM PlaceVoteJpaEntity v WHERE v.candidateId IN ($MEETUP_CANDIDATES)")
    fun deleteVotesOfMeetup(meetupId: Long)

    companion object {
        private const val MEETUP_CANDIDATES =
            "SELECT c.id FROM PlaceCandidateJpaEntity c WHERE c.meetupId = :meetupId"
        private const val GATHERING_CANDIDATES =
            "SELECT c.id FROM PlaceCandidateJpaEntity c, MeetupJpaEntity m " +
                "WHERE c.meetupId = m.id AND m.gatheringId = :gatheringId"
    }
}
