package com.ieum.planning.adapter.output.persistence.gathering

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query

interface GatheringJpaRepository : JpaRepository<GatheringJpaEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT g FROM GatheringJpaEntity g WHERE g.id = :id")
    fun findByIdForUpdate(id: Long): GatheringJpaEntity?

    // Entity 를 읽으면 1차 캐시에 남아 잠근 뒤에도 이전 값을 돌려준다
    @Query("SELECT g.id FROM GatheringJpaEntity g WHERE g.inviteCode = :inviteCode")
    fun findIdByInviteCode(inviteCode: String): Long?

    @Query(
        """
        SELECT g FROM GatheringJpaEntity g
        WHERE g.id IN (SELECT p.gatheringId FROM GatheringParticipantJpaEntity p WHERE p.memberId = :memberId)
        ORDER BY g.id DESC
        """,
    )
    fun findAllByMemberId(memberId: Long): List<GatheringJpaEntity>
}
