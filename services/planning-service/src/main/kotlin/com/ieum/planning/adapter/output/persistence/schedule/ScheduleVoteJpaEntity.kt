package com.ieum.planning.adapter.output.persistence.schedule

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "schedule_votes")
class ScheduleVoteJpaEntity(
    @Column(nullable = false, updatable = false)
    val candidateId: Long,
    @Column(nullable = false, updatable = false)
    val memberId: Long,
    @Column(nullable = false, updatable = false)
    val votedAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set
}
