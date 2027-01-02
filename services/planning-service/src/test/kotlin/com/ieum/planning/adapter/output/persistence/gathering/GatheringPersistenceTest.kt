package com.ieum.planning.adapter.output.persistence.gathering

import com.ieum.planning.application.port.output.GatheringParticipantRepository
import com.ieum.planning.application.port.output.GatheringRepository
import com.ieum.planning.domain.gathering.Gathering
import com.ieum.planning.domain.gathering.GatheringParticipant
import com.ieum.planning.domain.gathering.InviteCode
import com.ieum.planning.fixture.GatheringFixture
import com.ieum.planning.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.Instant
import java.util.concurrent.atomic.AtomicLong

/** 1차 캐시가 아니라 DB 의 값을 확인하도록 테스트 전체를 한 트랜잭션으로 묶지 않는다. */
@IntegrationTest
class GatheringPersistenceTest(
    @Autowired private val gatherings: GatheringRepository,
    @Autowired private val participants: GatheringParticipantRepository,
    @Autowired private val transactionManager: PlatformTransactionManager,
) {
    @Test
    fun `모임을 저장하고 조회하면 모든 값이 유지된다`() {
        val saved = gatherings.save(Gathering.create("주말 등산🙂", "첫 줄\n둘째 줄", 7, NOW))

        val found = requireNotNull(gatherings.findById(saved.requiredId()))

        assertThat(found).usingRecursiveComparison().isEqualTo(saved)
        assertThat(found.name).isEqualTo("주말 등산🙂")
        assertThat(found.description).isEqualTo("첫 줄\n둘째 줄")
        assertThat(found.createdAt).isEqualTo(NOW)
    }

    @Test
    fun `바꾼 정보와 초대 코드를 저장한다`() {
        val gathering = save()
        val before = gathering.inviteCode
        gathering.changeDetails("새 이름", "", LATER)
        gathering.reissueInviteCode(LATER)

        gatherings.save(gathering)

        val found = requireNotNull(gatherings.findById(gathering.requiredId()))
        assertThat(found.name).isEqualTo("새 이름")
        assertThat(found.description).isNull()
        assertThat(found.updatedAt).isEqualTo(LATER)
        assertThat(gatherings.findIdByInviteCode(before)).isNull()
        assertThat(gatherings.findIdByInviteCode(found.inviteCode)).isEqualTo(gathering.requiredId())
    }

    @Test
    fun `대소문자가 다른 초대 코드는 다른 코드다`() {
        val gathering = save()
        val swapped =
            gathering.inviteCode.value
                .map { if (it.isUpperCase()) it.lowercaseChar() else it.uppercaseChar() }
                .joinToString("")

        assertThat(gatherings.findIdByInviteCode(InviteCode(swapped))).isNull()
    }

    @Test
    fun `같은 회원을 한 모임에 두 번 저장할 수 없다`() {
        val id = save().requiredId()
        participants.add(GatheringParticipant(id, 1, NOW))

        assertThrows<DataIntegrityViolationException> { participants.add(GatheringParticipant(id, 1, LATER)) }
    }

    @Test
    fun `참여자를 참여한 순서로 조회한다`() {
        val id = save().requiredId()
        listOf(3L, 1L, 2L).forEach { participants.add(GatheringParticipant(id, it, NOW)) }

        assertThat(participants.findAll(id))
            .containsExactly(
                GatheringParticipant(id, 3, NOW),
                GatheringParticipant(id, 1, NOW),
                GatheringParticipant(id, 2, NOW),
            )
        assertThat(participants.exists(id, 1)).isTrue()
        assertThat(participants.exists(id, 4)).isFalse()
    }

    @Test
    fun `참여한 모임만 최신순으로 조회하고 모임별로 인원을 센다`() {
        val memberId = newMemberId()
        val first = save().requiredId()
        val second = save().requiredId()
        val notJoined = save().requiredId()
        listOf(first, second).forEach { participants.add(GatheringParticipant(it, memberId, NOW)) }
        listOf(first, notJoined).forEach { participants.add(GatheringParticipant(it, newMemberId(), NOW)) }

        assertThat(gatherings.findAllByMemberId(memberId).map { it.id }).containsExactly(second, first)
        assertThat(participants.countByGatheringIds(listOf(first, second)))
            .containsExactlyInAnyOrderEntriesOf(mapOf(first to 2, second to 1))
        assertThat(participants.countByGatheringIds(emptyList())).isEmpty()
    }

    @Test
    fun `한 명만 지우거나 모두 지운 뒤 모임을 지운다`() {
        val id = save().requiredId()
        val other = save().requiredId()
        listOf(1L, 2L, 3L).forEach { participants.add(GatheringParticipant(id, it, NOW)) }
        participants.add(GatheringParticipant(other, 1, NOW))

        inTransaction { participants.remove(id, 1) }
        assertThat(participants.findAll(id).map { it.memberId }).containsExactly(2, 3)

        inTransaction {
            participants.removeAll(id)
            gatherings.delete(id)
        }
        assertThat(gatherings.findById(id)).isNull()
        assertThat(participants.count(id)).isZero()
        assertThat(participants.count(other)).isEqualTo(1)
    }

    private fun save(): Gathering = gatherings.save(GatheringFixture.create(now = NOW))

    private fun inTransaction(block: () -> Unit) =
        TransactionTemplate(transactionManager).executeWithoutResult { block() }

    private fun Gathering.requiredId(): Long = requireNotNull(id)

    private companion object {
        val NOW: Instant = Instant.parse("2026-12-29T00:00:00.123456Z")
        val LATER: Instant = NOW.plusSeconds(60)
        private val memberIds = AtomicLong(1_000_000)

        fun newMemberId(): Long = memberIds.incrementAndGet()
    }
}
