package com.ieum.planning.adapter.output.persistence.schedule

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface ScheduleCandidateJpaRepository : JpaRepository<ScheduleCandidateJpaEntity, Long> {
    fun findAllByGatheringId(gatheringId: Long): List<ScheduleCandidateJpaEntity>

    @Modifying
    @Query("DELETE FROM ScheduleCandidateJpaEntity c WHERE c.id = :id")
    fun deleteCandidate(id: Long)

    @Modifying
    @Query("DELETE FROM ScheduleCandidateJpaEntity c WHERE c.gatheringId = :gatheringId")
    fun deleteCandidates(gatheringId: Long)
}
