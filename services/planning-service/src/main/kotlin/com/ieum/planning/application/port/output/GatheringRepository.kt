package com.ieum.planning.application.port.output

import com.ieum.planning.domain.gathering.Gathering
import com.ieum.planning.domain.gathering.InviteCode

interface GatheringRepository {
    /** 새 모임이면 ID 가 채워진 모임을 반환한다. */
    fun save(gathering: Gathering): Gathering

    fun findById(id: Long): Gathering?

    /** 트랜잭션이 끝날 때까지 다른 요청이 이 모임을 잠그지 못한다. */
    fun findByIdForUpdate(id: Long): Gathering?

    fun findIdByInviteCode(inviteCode: InviteCode): Long?

    /** 참여한 모임을 최신순으로 반환한다. */
    fun findAllByMemberId(memberId: Long): List<Gathering>

    /** 약속과 참여자를 먼저 지워야 한다. */
    fun delete(id: Long)
}
