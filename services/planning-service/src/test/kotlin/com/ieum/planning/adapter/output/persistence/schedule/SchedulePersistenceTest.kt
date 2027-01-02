package com.ieum.planning.adapter.output.persistence.schedule

import com.ieum.planning.application.port.output.GatheringRepository
import com.ieum.planning.application.port.output.MeetupRepository
import com.ieum.planning.application.port.output.ScheduleRepository
import com.ieum.planning.domain.meetup.Meetup
import com.ieum.planning.fixture.GatheringFixture
import com.ieum.planning.fixture.ScheduleFixture
import com.ieum.planning.fixture.ScheduleFixture.candidate
import com.ieum.planning.fixture.ScheduleFixture.slot
import com.ieum.planning.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.util.TimeZone

/** 1차 캐시가 아니라 DB 의 값을 확인하도록 테스트 전체를 한 트랜잭션으로 묶지 않는다. */
@IntegrationTest
class SchedulePersistenceTest(
    @Autowired private val gatherings: GatheringRepository,
    @Autowired private val meetups: MeetupRepository,
    @Autowired private val schedules: ScheduleRepository,
    @Autowired private val jdbcTemplate: JdbcTemplate,
    @Autowired private val transactionManager: PlatformTransactionManager,
) {
    private val gatheringId = saveGathering()
    private val meetupId = saveMeetup()

    @ParameterizedTest
    @ValueSource(strings = ["Asia/Seoul", "UTC", "America/New_York"])
    fun `서버의 시간대와 상관없이 날짜와 시간을 그대로 저장한다`(zone: String) {
        val before = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            val saved = schedules.addCandidate(candidate(id = null, meetupId = meetupId))

            val stored =
                jdbcTemplate.queryForObject(
                    "SELECT CONCAT(event_date, ' ', start_time) FROM schedule_candidates WHERE id = ?",
                    String::class.java,
                    saved.id,
                )
            assertThat(stored).isEqualTo("2027-01-16 19:00:00")
            assertThat(schedules.find(meetupId).candidates).containsExactly(saved)
        } finally {
            TimeZone.setDefault(before)
        }
    }

    @Test
    fun `시간이 없는 후보를 저장한다`() {
        val saved = add(null)

        assertThat(
            schedules
                .find(meetupId)
                .candidates
                .single()
                .slot,
        ).isEqualTo(slot(startTime = null))
        assertThat(saved).isPositive()
    }

    @Test
    fun `투표한 순서로 조회하고 같은 표는 한 번만 저장한다`() {
        val id = add("19:00")
        listOf(3L, 1L, 3L).forEach { schedules.addVote(id, it, ScheduleFixture.CREATED_AT) }

        assertThat(voters()).containsExactly(listOf(3L, 1L))

        inTransaction { schedules.removeVote(id, 3) }
        assertThat(voters()).containsExactly(listOf(1L))
    }

    @Test
    fun `확정과 취소를 저장한다`() {
        val id = add("19:00")

        schedules.changeConfirmation(id, ScheduleFixture.CREATED_AT)
        assertThat(schedules.find(meetupId).confirmed?.confirmedAt).isEqualTo(ScheduleFixture.CREATED_AT)

        schedules.changeConfirmation(id, null)
        assertThat(schedules.find(meetupId).confirmed).isNull()
    }

    @Test
    fun `약속을 저장하고 이름을 바꾸고 다른 모임의 약속과 구분한다`() {
        val second = saveMeetup()
        val otherGathering = saveGathering()
        val renamed = requireNotNull(meetups.find(gatheringId, meetupId)).apply { rename("2월 산행") }
        meetups.save(renamed)

        assertThat(meetups.findAll(gatheringId).map { it.id to it.name })
            .containsExactly(second to "1월 산행", meetupId to "2월 산행")
        assertThat(meetups.count(gatheringId)).isEqualTo(2)
        assertThat(meetups.find(otherGathering, meetupId)).isNull()
    }

    @Test
    fun `약속마다 후보 수와 확정된 일정을 모아 조회한다`() {
        val empty = saveMeetup()
        add("10:00")
        schedules.changeConfirmation(add(null), ScheduleFixture.CREATED_AT)

        assertThat(schedules.countCandidates(listOf(meetupId, empty))).isEqualTo(mapOf(meetupId to 2))
        assertThat(schedules.findConfirmedSlots(listOf(meetupId, empty)))
            .isEqualTo(mapOf(meetupId to slot(startTime = null)))
        assertThat(schedules.countCandidates(emptyList())).isEmpty()
        assertThat(schedules.findConfirmedSlots(emptyList())).isEmpty()
    }

    @Test
    fun `표가 있는 후보와 약속과 모임을 지우고 나머지는 그대로 둔다`() {
        val first = add("10:00")
        val second = add("19:00")
        val sibling = saveMeetup()
        val siblingCandidate = add("19:00", sibling)
        val other = saveMeetup(saveGathering())
        val otherCandidate = add("19:00", other)
        listOf(first, second, siblingCandidate, otherCandidate).forEach { id ->
            listOf(1L, 2L).forEach { schedules.addVote(id, it, ScheduleFixture.CREATED_AT) }
        }

        inTransaction { schedules.removeVotes(gatheringId, 1) }
        assertThat(voters()).containsExactly(listOf(2L), listOf(2L))
        assertThat(voters(sibling)).containsExactly(listOf(2L))

        inTransaction { schedules.removeCandidate(first) }
        assertThat(schedules.find(meetupId).candidates.map { it.id }).containsExactly(second)

        inTransaction {
            schedules.removeByMeetup(meetupId)
            meetups.delete(meetupId)
        }
        assertThat(meetups.findAll(gatheringId).map { it.id }).containsExactly(sibling)
        assertThat(voters(sibling)).containsExactly(listOf(2L))

        inTransaction {
            schedules.removeAll(gatheringId)
            meetups.removeAll(gatheringId)
            gatherings.delete(gatheringId)
        }
        assertThat(schedules.find(sibling).candidates).isEmpty()
        assertThat(voters(other)).containsExactly(listOf(1L, 2L))
    }

    private fun saveGathering(): Long = requireNotNull(gatherings.save(GatheringFixture.create()).id)

    private fun saveMeetup(gatheringId: Long = this.gatheringId): Long =
        requireNotNull(meetups.save(Meetup.create(gatheringId, "1월 산행", 1, 0, ScheduleFixture.CREATED_AT)).id)

    private fun add(
        time: String?,
        meetupId: Long = this.meetupId,
    ): Long =
        requireNotNull(
            schedules.addCandidate(candidate(id = null, meetupId = meetupId, slot = slot(startTime = time))).id,
        )

    private fun voters(meetupId: Long = this.meetupId) = schedules.find(meetupId).candidates.map { it.voterIds }

    private fun inTransaction(block: () -> Unit) =
        TransactionTemplate(transactionManager).executeWithoutResult { block() }
}
