package com.ieum.member.fixture

import com.ieum.member.domain.member.Member
import java.time.Instant

/**
 * 도메인의 생성 규칙을 그대로 따른다. 잘못된 값을 넘기면 예외가 난다.
 * 이미지를 지우는 테스트가 기대므로 [create] 의 profileImage 기본값은 null 이 아니어야 한다.
 */
object MemberFixture {
    private const val PROFILE_IMAGE = "https://example.com/profile.png"
    val CREATED_AT: Instant = Instant.parse("2026-12-27T00:00:00Z")

    fun create(
        nickname: String = "이음",
        profileImage: String? = PROFILE_IMAGE,
        now: Instant = CREATED_AT,
    ): Member = Member.create(nickname, profileImage, now)

    /** [Member.restore] 는 검증하지 않으므로 [create] 를 먼저 거친다. */
    fun createWithId(
        id: Long = 1L,
        nickname: String = "이음",
        profileImage: String? = PROFILE_IMAGE,
        now: Instant = CREATED_AT,
    ): Member =
        with(create(nickname, profileImage, now)) {
            Member.restore(id, this.nickname, this.profileImage, status, createdAt, updatedAt)
        }
}
