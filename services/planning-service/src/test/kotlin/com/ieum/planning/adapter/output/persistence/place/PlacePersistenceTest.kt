package com.ieum.planning.adapter.output.persistence.place

import com.ieum.planning.application.port.output.GatheringRepository
import com.ieum.planning.application.port.output.MeetupRepository
import com.ieum.planning.application.port.output.PlaceRepository
import com.ieum.planning.domain.meetup.Meetup
import com.ieum.planning.domain.place.Place
import com.ieum.planning.fixture.GatheringFixture
import com.ieum.planning.fixture.PlaceFixture
import com.ieum.planning.fixture.PlaceFixture.place
import com.ieum.planning.fixture.PlaceFixture.placeCandidate
import com.ieum.planning.support.IntegrationTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate

/** 1차 캐시가 아니라 DB 의 값을 확인하도록 테스트 전체를 한 트랜잭션으로 묶지 않는다. */
@IntegrationTest
class PlacePersistenceTest(
    @Autowired private val gatherings: GatheringRepository,
    @Autowired private val meetups: MeetupRepository,
    @Autowired private val places: PlaceRepository,
    @Autowired private val transactionManager: PlatformTransactionManager,
) {
    private val gatheringId = saveGathering()
    private val meetupId = saveMeetup()

    @Test
    fun `가장 긴 값과 비운 값을 그대로 저장한다`() {
        val prefix = "https://naver.me/"
        val longest = Place.of("가".repeat(50), prefix + "a".repeat(500 - prefix.length), "나".repeat(100))
        add(longest)
        add(place("봄", null, null))

        assertThat(places.find(meetupId).candidates.map { it.place }).containsExactly(longest, Place("봄", null, null))
    }

    @Test
    fun `저장한 후보와 다시 조회한 후보가 같다`() {
        val saved = places.addCandidate(placeCandidate(id = null, meetupId = meetupId))

        assertThat(places.find(meetupId).candidates).containsExactly(saved)
    }

    @Test
    fun `투표한 순서로 조회하고 같은 표는 한 번만 저장한다`() {
        val id = add()
        listOf(3L, 1L, 3L).forEach { places.addVote(id, it, PlaceFixture.CREATED_AT) }

        assertThat(voters()).containsExactly(listOf(3L, 1L))

        inTransaction { places.removeVote(id, 3) }
        assertThat(voters()).containsExactly(listOf(1L))
    }

    @Test
    fun `확정과 취소를 저장하고 확정된 장소 이름을 모아 조회한다`() {
        val other = saveMeetup()
        add(place("어니언", null), other)
        val id = add()

        places.changeConfirmation(id, PlaceFixture.CREATED_AT)
        assertThat(places.find(meetupId).confirmed?.confirmedAt).isEqualTo(PlaceFixture.CREATED_AT)
        assertThat(places.findConfirmedNames(listOf(meetupId, other))).isEqualTo(mapOf(meetupId to "대림창고"))
        assertThat(places.findConfirmedNames(emptyList())).isEmpty()

        places.changeConfirmation(id, null)
        assertThat(places.find(meetupId).confirmed).isNull()
    }

    @Test
    fun `표가 있는 후보와 약속과 모임을 지우고 나머지는 그대로 둔다`() {
        val first = add()
        val second = add(place("어니언", null))
        val sibling = saveMeetup()
        val siblingCandidate = add(meetupId = sibling)
        val other = saveMeetup(saveGathering())
        val otherCandidate = add(meetupId = other)
        listOf(first, second, siblingCandidate, otherCandidate).forEach { id ->
            listOf(1L, 2L).forEach { places.addVote(id, it, PlaceFixture.CREATED_AT) }
        }

        inTransaction { places.removeVotes(gatheringId, 1) }
        assertThat(voters()).containsExactly(listOf(2L), listOf(2L))
        assertThat(voters(sibling)).containsExactly(listOf(2L))
        assertThat(voters(other)).containsExactly(listOf(1L, 2L))

        inTransaction { places.removeCandidate(first) }
        assertThat(places.find(meetupId).candidates.map { it.id }).containsExactly(second)

        inTransaction {
            places.removeByMeetup(meetupId)
            meetups.delete(meetupId)
        }
        assertThat(voters(sibling)).containsExactly(listOf(2L))

        inTransaction {
            places.removeAll(gatheringId)
            meetups.removeAll(gatheringId)
            gatherings.delete(gatheringId)
        }
        assertThat(places.find(sibling).candidates).isEmpty()
        assertThat(voters(other)).containsExactly(listOf(1L, 2L))
    }

    private fun saveGathering(): Long = requireNotNull(gatherings.save(GatheringFixture.create()).id)

    private fun saveMeetup(gatheringId: Long = this.gatheringId): Long =
        requireNotNull(meetups.save(Meetup.create(gatheringId, "1월 산행", 1, 0, PlaceFixture.CREATED_AT)).id)

    private fun add(
        place: Place = place(),
        meetupId: Long = this.meetupId,
    ): Long = requireNotNull(places.addCandidate(placeCandidate(id = null, meetupId = meetupId, place = place)).id)

    private fun voters(meetupId: Long = this.meetupId) = places.find(meetupId).candidates.map { it.voterIds }

    private fun inTransaction(block: () -> Unit) =
        TransactionTemplate(transactionManager).executeWithoutResult { block() }
}
