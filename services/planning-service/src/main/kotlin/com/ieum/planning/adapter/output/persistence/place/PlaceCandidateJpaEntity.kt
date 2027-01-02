package com.ieum.planning.adapter.output.persistence.place

import com.ieum.planning.domain.place.MapLink
import com.ieum.planning.domain.place.Place
import com.ieum.planning.domain.place.PlaceCandidate
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "place_candidates")
class PlaceCandidateJpaEntity(
    @Column(nullable = false, updatable = false)
    val meetupId: Long,
    @Column(nullable = false, updatable = false)
    val name: String,
    @Column(updatable = false)
    val mapUrl: String?,
    @Column(updatable = false)
    val memo: String?,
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

    /** 규칙이 바뀌어도 기존 장소를 읽을 수 있도록 검증하지 않는다. */
    fun toDomain(voterIds: List<Long>): PlaceCandidate =
        PlaceCandidate(
            id = id,
            meetupId = meetupId,
            place = Place(name, mapUrl?.let(::MapLink), memo),
            proposerId = proposerId,
            createdAt = createdAt,
            confirmedAt = confirmedAt,
            voterIds = voterIds,
        )

    companion object {
        fun from(candidate: PlaceCandidate): PlaceCandidateJpaEntity =
            PlaceCandidateJpaEntity(
                meetupId = candidate.meetupId,
                name = candidate.place.name,
                mapUrl = candidate.place.mapLink?.value,
                memo = candidate.place.memo,
                proposerId = candidate.proposerId,
                createdAt = candidate.createdAt,
                confirmedAt = candidate.confirmedAt,
            )
    }
}
