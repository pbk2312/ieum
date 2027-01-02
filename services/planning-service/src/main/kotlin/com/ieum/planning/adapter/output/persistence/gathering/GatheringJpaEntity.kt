package com.ieum.planning.adapter.output.persistence.gathering

import com.ieum.planning.domain.gathering.Gathering
import com.ieum.planning.domain.gathering.InviteCode
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "gatherings")
class GatheringJpaEntity(
    name: String,
    description: String?,
    @Column(nullable = false, updatable = false)
    val ownerId: Long,
    inviteCode: String,
    @Column(nullable = false, updatable = false)
    val createdAt: Instant,
    updatedAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    @Column(nullable = false, length = 30)
    var name: String = name
        protected set

    @Column(length = 500)
    var description: String? = description
        protected set

    @Column(nullable = false, length = 22)
    var inviteCode: String = inviteCode
        protected set

    @Column(nullable = false)
    var updatedAt: Instant = updatedAt
        protected set

    fun update(gathering: Gathering) {
        name = gathering.name
        description = gathering.description
        inviteCode = gathering.inviteCode.value
        updatedAt = gathering.updatedAt
    }

    fun toDomain(): Gathering =
        Gathering.restore(
            id = requireNotNull(id) { "저장하지 않은 모임 Entity 입니다." },
            name = name,
            description = description,
            ownerId = ownerId,
            inviteCode = InviteCode(inviteCode),
            createdAt = createdAt,
            updatedAt = updatedAt,
        )

    companion object {
        fun from(gathering: Gathering): GatheringJpaEntity =
            GatheringJpaEntity(
                name = gathering.name,
                description = gathering.description,
                ownerId = gathering.ownerId,
                inviteCode = gathering.inviteCode.value,
                createdAt = gathering.createdAt,
                updatedAt = gathering.updatedAt,
            )
    }
}
