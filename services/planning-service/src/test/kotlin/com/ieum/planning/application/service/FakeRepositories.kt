package com.ieum.planning.application.service

import com.ieum.planning.application.port.output.GatheringParticipantRepository
import com.ieum.planning.application.port.output.GatheringRepository
import com.ieum.planning.domain.gathering.Gathering
import com.ieum.planning.domain.gathering.GatheringParticipant
import com.ieum.planning.domain.gathering.InviteCode

/** 저장하지 않은 변경이 조회 결과에 섞이지 않도록 항상 복사본을 주고받는다. */
class FakeGatheringRepository(
    private val participants: FakeGatheringParticipantRepository,
) : GatheringRepository {
    private val gatherings = linkedMapOf<Long, Gathering>()
    private var lastId = 0L

    override fun save(gathering: Gathering): Gathering {
        val id = gathering.id ?: ++lastId
        gatherings[id] = gathering.copyWith(id)
        return gathering.copyWith(id)
    }

    override fun findById(id: Long): Gathering? = gatherings[id]?.copyWith(id)

    override fun findByIdForUpdate(id: Long): Gathering? = findById(id)

    override fun findIdByInviteCode(inviteCode: InviteCode): Long? =
        gatherings.entries.find { it.value.inviteCode == inviteCode }?.key

    override fun findAllByMemberId(memberId: Long): List<Gathering> =
        gatherings.keys
            .filter { participants.exists(it, memberId) }
            .sortedDescending()
            .mapNotNull(::findById)

    override fun delete(id: Long) {
        check(participants.count(id) == 0) { "참여자가 남은 모임은 외래 키 때문에 지울 수 없습니다." }
        gatherings.remove(id)
    }

    private fun Gathering.copyWith(id: Long): Gathering =
        Gathering.restore(id, name, description, ownerId, inviteCode, createdAt, updatedAt)
}

class FakeGatheringParticipantRepository : GatheringParticipantRepository {
    private val participants = mutableListOf<GatheringParticipant>()

    override fun add(participant: GatheringParticipant) {
        check(!exists(participant.gatheringId, participant.memberId)) { "이미 참여한 회원입니다." }
        participants += participant
    }

    override fun exists(
        gatheringId: Long,
        memberId: Long,
    ): Boolean = participants.any { it.gatheringId == gatheringId && it.memberId == memberId }

    override fun findAll(gatheringId: Long): List<GatheringParticipant> =
        participants.filter { it.gatheringId == gatheringId }

    override fun count(gatheringId: Long): Int = findAll(gatheringId).size

    override fun countByGatheringIds(gatheringIds: Collection<Long>): Map<Long, Int> =
        participants.filter { it.gatheringId in gatheringIds }.groupingBy { it.gatheringId }.eachCount()

    override fun remove(
        gatheringId: Long,
        memberId: Long,
    ) {
        participants.removeIf { it.gatheringId == gatheringId && it.memberId == memberId }
    }

    override fun removeAll(gatheringId: Long) {
        participants.removeIf { it.gatheringId == gatheringId }
    }
}
