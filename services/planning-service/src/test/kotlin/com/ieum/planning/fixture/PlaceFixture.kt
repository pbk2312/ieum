package com.ieum.planning.fixture

import com.ieum.planning.domain.place.MapLink
import com.ieum.planning.domain.place.Place
import com.ieum.planning.domain.place.PlaceCandidate
import java.time.Instant

object PlaceFixture {
    const val PROPOSER_ID = 2L
    const val MAP_URL = "https://naver.me/abc123"
    val CREATED_AT: Instant = Instant.parse("2027-01-02T00:00:00Z")

    fun place(
        name: String = "대림창고",
        mapUrl: String? = MAP_URL,
        memo: String? = "2층 자리 넓음",
    ): Place = Place(name, mapUrl?.let(::MapLink), memo)

    /** 이미 저장된 후보처럼 만든다. 생성 규칙은 검사하지 않는다. */
    fun placeCandidate(
        id: Long? = 1,
        meetupId: Long = 1,
        place: Place = place(),
        proposerId: Long = PROPOSER_ID,
        confirmedAt: Instant? = null,
    ): PlaceCandidate =
        PlaceCandidate(
            id = id,
            meetupId = meetupId,
            place = place,
            proposerId = proposerId,
            createdAt = CREATED_AT,
            confirmedAt = confirmedAt,
        )
}
