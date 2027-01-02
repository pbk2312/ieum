package com.ieum.planning.fixture

import com.ieum.planning.domain.gathering.Gathering
import java.time.Instant

/**
 * 도메인의 생성 규칙을 그대로 따른다. 잘못된 값을 넘기면 예외가 난다.
 * 설명을 지우는 테스트가 기대므로 [create] 의 description 기본값은 null 이 아니어야 한다.
 */
object GatheringFixture {
    const val OWNER_ID = 1L
    val CREATED_AT: Instant = Instant.parse("2026-12-29T00:00:00Z")

    fun create(
        name: String = "주말 등산",
        description: String? = "북한산",
        ownerId: Long = OWNER_ID,
        now: Instant = CREATED_AT,
    ): Gathering = Gathering.create(name, description, ownerId, now)
}
