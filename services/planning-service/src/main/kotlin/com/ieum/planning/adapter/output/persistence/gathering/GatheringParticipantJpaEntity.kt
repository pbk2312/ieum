package com.ieum.planning.adapter.output.persistence.gathering

import com.ieum.planning.domain.gathering.GatheringParticipant
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "gathering_participants")
class GatheringParticipantJpaEntity(
    @Column(nullable = false, updatable = false)
    val gatheringId: Long,
    @Column(nullable = false, updatable = false)
    val memberId: Long,
    @Column(nullable = false, updatable = false)
    val joinedAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    fun toDomain(): GatheringParticipant = GatheringParticipant(gatheringId, memberId, joinedAt)

    companion object {
        fun from(participant: GatheringParticipant): GatheringParticipantJpaEntity =
            GatheringParticipantJpaEntity(participant.gatheringId, participant.memberId, participant.joinedAt)
    }
}
