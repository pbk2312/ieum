package com.ieum.planning.domain.gathering

import com.ieum.planning.domain.exception.BusinessException
import com.ieum.planning.domain.exception.ErrorCode
import com.ieum.planning.fixture.GatheringFixture
import com.ieum.planning.fixture.GatheringFixture.CREATED_AT
import com.ieum.planning.fixture.GatheringFixture.OWNER_ID
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.Instant

class GatheringTest {
    @Test
    fun `이름의 앞뒤 공백을 지우고 만든 회원이 모임장이 된다`() {
        val gathering = Gathering.create("  주말 등산  ", "북한산", OWNER_ID, CREATED_AT)

        assertThat(gathering.name).isEqualTo("주말 등산")
        assertThat(gathering.description).isEqualTo("북한산")
        assertThat(gathering.isOwner(OWNER_ID)).isTrue()
        assertThat(gathering.isOwner(OTHER)).isFalse()
        assertThat(gathering.createdAt).isEqualTo(CREATED_AT)
        assertThat(gathering.updatedAt).isEqualTo(CREATED_AT)
    }

    @Test
    fun `이름은 2자와 30자를 허용한다`() {
        assertThat(GatheringFixture.create(name = "가나").name).hasSize(2)
        assertThat(GatheringFixture.create(name = "가".repeat(30)).name).hasSize(30)
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "  ", "가", " 가 ", "가\n나", "가\u0000나", "가나\u200B", "\u3164\u3164", "가 \uFE0F"])
    fun `짧거나 보이지 않는 문자가 있는 이름을 거부한다`(name: String) {
        assertInvalid { GatheringFixture.create(name = name) }
    }

    @Test
    fun `30자를 넘는 이름을 거부한다`() {
        assertInvalid { GatheringFixture.create(name = "가".repeat(31)) }
    }

    @Test
    fun `가족 이모지처럼 묶인 이모지는 이름에 쓸 수 있다`() {
        assertThat(GatheringFixture.create(name = "가족 👨‍👩‍👧").name).isEqualTo("가족 👨‍👩‍👧")
    }

    @Test
    fun `설명은 줄바꿈과 500자를 허용한다`() {
        assertThat(GatheringFixture.create(description = "첫 줄\n둘째 줄").description).isEqualTo("첫 줄\n둘째 줄")
        assertThat(GatheringFixture.create(description = "가".repeat(500)).description).hasSize(500)
    }

    @Test
    fun `설명이 없거나 비어 있으면 null 이다`() {
        assertThat(GatheringFixture.create(description = null).description).isNull()
        assertThat(GatheringFixture.create(description = " \n ").description).isNull()
    }

    @Test
    fun `500자를 넘거나 제어 문자가 있는 설명을 거부한다`() {
        assertInvalid { GatheringFixture.create(description = "가".repeat(501)) }
        assertInvalid { GatheringFixture.create(description = "가\u0000") }
        assertInvalid { GatheringFixture.create(description = "가\u202E나") }
    }

    @Test
    fun `null 인 값은 그대로 두고 나머지만 바꾼다`() {
        val gathering = GatheringFixture.create(name = "이전 이름", description = "이전 설명")

        gathering.changeDetails(name = "새 이름", description = null, now = LATER)

        assertThat(gathering.name).isEqualTo("새 이름")
        assertThat(gathering.description).isEqualTo("이전 설명")
        assertThat(gathering.createdAt).isEqualTo(CREATED_AT)
        assertThat(gathering.updatedAt).isEqualTo(LATER)

        gathering.changeDetails(name = null, description = "", now = LATER)

        assertThat(gathering.name).isEqualTo("새 이름")
        assertThat(gathering.description).isNull()
    }

    @Test
    fun `설명이 잘못되면 이름도 바꾸지 않는다`() {
        val gathering = GatheringFixture.create(name = "이전 이름")

        assertInvalid { gathering.changeDetails("새 이름", "가".repeat(501), LATER) }

        assertThat(gathering.name).isEqualTo("이전 이름")
        assertThat(gathering.updatedAt).isEqualTo(CREATED_AT)
    }

    @Test
    fun `모임장이 아니면 FORBIDDEN 이다`() {
        val gathering = GatheringFixture.create()

        assertDoesNotThrow { gathering.requireOwner(OWNER_ID) }
        assertThat(assertThrows<BusinessException> { gathering.requireOwner(OTHER) }.errorCode)
            .isEqualTo(ErrorCode.FORBIDDEN)
    }

    @Test
    fun `30명이 차면 참여할 수 없다`() {
        val gathering = GatheringFixture.create()

        assertDoesNotThrow { gathering.requireCanJoin(29) }
        assertThat(assertThrows<BusinessException> { gathering.requireCanJoin(30) }.errorCode)
            .isEqualTo(ErrorCode.CONFLICT)
    }

    @Test
    fun `모임장은 나갈 수 없다`() {
        val gathering = GatheringFixture.create()

        assertDoesNotThrow { gathering.requireCanLeave(OTHER) }
        assertThat(assertThrows<BusinessException> { gathering.requireCanLeave(OWNER_ID) }.errorCode)
            .isEqualTo(ErrorCode.CONFLICT)
    }

    @Test
    fun `초대 코드를 재발급하면 이전 코드와 다르다`() {
        val gathering = GatheringFixture.create()
        val before = gathering.inviteCode

        gathering.reissueInviteCode(LATER)

        assertThat(gathering.inviteCode).isNotEqualTo(before)
        assertThat(gathering.updatedAt).isEqualTo(LATER)
    }

    @Test
    fun `초대 코드는 URL 에 쓸 수 있는 22자다`() {
        val codes = List(100) { InviteCode.generate().value }

        assertThat(codes).allMatch { it.matches(Regex("[A-Za-z0-9_-]{22}")) }.doesNotHaveDuplicates()
    }

    private fun assertInvalid(block: () -> Unit) {
        assertThat(assertThrows<BusinessException> { block() }.errorCode).isEqualTo(ErrorCode.INVALID_INPUT)
    }

    private companion object {
        const val OTHER = 2L
        val LATER: Instant = CREATED_AT.plusSeconds(60)
    }
}
