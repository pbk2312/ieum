package com.ieum.planning.adapter.output.persistence.meetup

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface MeetupJpaRepository : JpaRepository<MeetupJpaEntity, Long> {
    fun findByIdAndGatheringId(
        id: Long,
        gatheringId: Long,
    ): MeetupJpaEntity?

    fun findAllByGatheringIdOrderByIdDesc(gatheringId: Long): List<MeetupJpaEntity>

    fun countByGatheringId(gatheringId: Long): Int

    @Modifying
    @Query("DELETE FROM MeetupJpaEntity m WHERE m.id = :id")
    fun deleteMeetup(id: Long)

    @Modifying
    @Query("DELETE FROM MeetupJpaEntity m WHERE m.gatheringId = :gatheringId")
    fun deleteMeetups(gatheringId: Long)
}
