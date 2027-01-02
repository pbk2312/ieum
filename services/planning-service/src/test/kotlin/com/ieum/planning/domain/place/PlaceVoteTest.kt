package com.ieum.planning.domain.place

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import com.ieum.planning.fixture.PlaceFixture
import com.ieum.planning.fixture.PlaceFixture.place
import com.ieum.planning.fixture.PlaceFixture.placeCandidate
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class PlaceVoteTest {
    @Test
    fun `장소를 후보로 올린다`() {
        val proposed = propose(PlaceVote(emptyList()), place())

        assertThat(proposed.place).isEqualTo(place())
        assertThat(proposed.proposerId).isEqualTo(MEMBER)
        assertThat(proposed.confirmedAt).isNull()
    }

    @Test
    fun `이미 올라온 장소는 올릴 수 없다`() {
        val vote = PlaceVote(listOf(placeCandidate()))

        assertError(ErrorCode.CONFLICT) { propose(vote, place("다른 이름")) }
        propose(vote, place(mapUrl = "https://naver.me/other"))
    }

    @Test
    fun `후보는 20개까지 올릴 수 있다`() {
        fun voteOf(count: Int) =
            PlaceVote((1..count).map { placeCandidate(id = it.toLong(), place = place("장소 $it", null)) })

        propose(voteOf(19), place())
        assertError(ErrorCode.CONFLICT) { propose(voteOf(20), place()) }
    }

    @Test
    fun `후보는 올린 순서다`() {
        val vote = PlaceVote(listOf(placeCandidate(3), placeCandidate(1), placeCandidate(2)))

        assertThat(vote.candidates.map { it.id }).containsExactly(1, 2, 3)
    }

    @Test
    fun `후보는 올린 사람과 모임장만 삭제할 수 있다`() {
        val vote = PlaceVote(listOf(placeCandidate(proposerId = MEMBER)))

        vote.requireCanRemove(1, MEMBER, isOwner = false)
        vote.requireCanRemove(1, OTHER, isOwner = true)
        assertError(ErrorCode.FORBIDDEN) { vote.requireCanRemove(1, OTHER, isOwner = false) }
    }

    @Test
    fun `확정한 뒤에는 후보와 투표를 바꿀 수 없다`() {
        val vote =
            PlaceVote(
                listOf(
                    placeCandidate(1, confirmedAt = PlaceFixture.CREATED_AT),
                    placeCandidate(2, place = place("어니언", null)),
                ),
            )

        assertThat(vote.confirmed?.id).isEqualTo(1)
        vote.requireCanConfirm(1)
        assertError(ErrorCode.CONFLICT) { propose(vote, place("봄", null)) }
        assertError(ErrorCode.CONFLICT) { vote.requireCanVote(2) }
        assertError(ErrorCode.CONFLICT) { vote.requireCanRemove(2, MEMBER, isOwner = true) }
        assertError(ErrorCode.CONFLICT) { vote.requireCanConfirm(2) }
    }

    @Test
    fun `이 약속에 없는 후보는 찾을 수 없다`() {
        val vote = PlaceVote(listOf(placeCandidate(1)))

        assertError(ErrorCode.NOT_FOUND) { vote.requireCanVote(2) }
        assertError(ErrorCode.NOT_FOUND) { vote.requireCanRemove(2, MEMBER, isOwner = true) }
        assertError(ErrorCode.NOT_FOUND) { vote.requireCanConfirm(2) }
    }

    private fun propose(
        vote: PlaceVote,
        place: Place,
    ) = vote.propose(1, place, MEMBER, PlaceFixture.CREATED_AT)

    private fun assertError(
        expected: ErrorCode,
        block: () -> Unit,
    ) {
        assertThat(assertThrows<BusinessException> { block() }.errorCode).isEqualTo(expected)
    }

    private companion object {
        const val MEMBER = 2L
        const val OTHER = 3L
    }
}
