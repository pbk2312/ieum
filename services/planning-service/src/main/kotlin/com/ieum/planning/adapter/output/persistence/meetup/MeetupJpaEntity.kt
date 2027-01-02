package com.ieum.planning.adapter.output.persistence.meetup

import com.ieum.planning.domain.meetup.Meetup
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "meetups")
class MeetupJpaEntity(
    @Column(nullable = false, updatable = false)
    val gatheringId: Long,
    name: String,
    @Column(nullable = false, updatable = false)
    val creatorId: Long,
    @Column(nullable = false, updatable = false)
    val createdAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    @Column(nullable = false, length = 30)
    var name: String = name
        protected set

    fun update(meetup: Meetup) {
        name = meetup.name
    }

    fun toDomain(): Meetup =
        Meetup.restore(
            id = requireNotNull(id) { "저장하지 않은 약속 Entity 입니다." },
            gatheringId = gatheringId,
            name = name,
            creatorId = creatorId,
            createdAt = createdAt,
        )

    companion object {
        fun from(meetup: Meetup): MeetupJpaEntity =
            MeetupJpaEntity(
                gatheringId = meetup.gatheringId,
                name = meetup.name,
                creatorId = meetup.creatorId,
                createdAt = meetup.createdAt,
            )
    }
}
