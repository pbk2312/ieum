package com.ieum.planning.adapter.output.persistence.schedule

import com.ieum.planning.domain.schedule.ScheduleCandidate
import com.ieum.planning.domain.schedule.ScheduleSlot
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

@Entity
@Table(name = "schedule_candidates")
class ScheduleCandidateJpaEntity(
    @Column(nullable = false, updatable = false)
    val gatheringId: Long,
    // 기본 매핑은 java.sql 타입을 거치며 hibernate.jdbc.time_zone 만큼 값을 옮긴다
    @JdbcTypeCode(SqlTypes.LOCAL_DATE)
    @Column(nullable = false, updatable = false)
    val eventDate: LocalDate,
    @JdbcTypeCode(SqlTypes.LOCAL_TIME)
    @Column(updatable = false)
    val startTime: LocalTime?,
    @Column(nullable = false, updatable = false)
    val proposerId: Long,
    @Column(nullable = false, updatable = false)
    val createdAt: Instant,
    confirmedAt: Instant?,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    var confirmedAt: Instant? = confirmedAt
        protected set

    fun changeConfirmation(confirmedAt: Instant?) {
        this.confirmedAt = confirmedAt
    }

    fun toDomain(voterIds: List<Long>): ScheduleCandidate =
        ScheduleCandidate(
            id = id,
            gatheringId = gatheringId,
            slot = ScheduleSlot(eventDate, startTime),
            proposerId = proposerId,
            createdAt = createdAt,
            confirmedAt = confirmedAt,
            voterIds = voterIds,
        )

    companion object {
        fun from(candidate: ScheduleCandidate): ScheduleCandidateJpaEntity =
            ScheduleCandidateJpaEntity(
                gatheringId = candidate.gatheringId,
                eventDate = candidate.slot.date,
                startTime = candidate.slot.startTime,
                proposerId = candidate.proposerId,
                createdAt = candidate.createdAt,
                confirmedAt = candidate.confirmedAt,
            )
    }
}
