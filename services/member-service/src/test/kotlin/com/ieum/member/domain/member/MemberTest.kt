package com.ieum.member.domain.member

import com.ieum.member.domain.exception.BusinessException
import com.ieum.member.domain.exception.ErrorCode
import com.ieum.member.fixture.MemberFixture
import com.ieum.member.fixture.MemberFixture.CREATED_AT
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.Instant

class MemberTest {
    @Test
    fun `회원을 생성하면 활성 상태이고 생성 시각과 수정 시각이 같다`() {
        val member = Member.create(nickname = "이음", profileImage = IMAGE, now = CREATED_AT)

        assertThat(member.id).isNull()
        assertThat(member.nickname).isEqualTo("이음")
        assertThat(member.profileImage).isEqualTo(IMAGE)
        assertThat(member.status).isEqualTo(MemberStatus.ACTIVE)
        assertThat(member.createdAt).isEqualTo(CREATED_AT)
        assertThat(member.updatedAt).isEqualTo(CREATED_AT)
    }

    @Test
    fun `닉네임의 앞뒤 공백은 제거한다`() {
        assertThat(MemberFixture.create(nickname = "  이음  ").nickname).isEqualTo("이음")
    }

    @ParameterizedTest
    @ValueSource(ints = [2, 20])
    fun `닉네임은 2자부터 20자까지 허용한다`(length: Int) {
        assertThat(MemberFixture.create(nickname = "가".repeat(length)).nickname).hasSize(length)
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "   ", "가", " 가 ", "가나다라마바사아자차카타파하가나다라마바사", "이\n음", "이\u0000음"])
    fun `길이를 벗어나거나 제어 문자가 있는 닉네임은 거부한다`(nickname: String) {
        assertInvalidInput { MemberFixture.create(nickname = nickname) }
    }

    @ParameterizedTest
    @ValueSource(
        ints = [
            0x00AD, 0x034F, 0x115F, 0x1160, 0x200B, 0x202E, 0x2060, 0x2066, 0x2800, 0x3164, 0xFEFF, 0xFFA0, 0xE0041,
        ],
    )
    fun `보이지 않는 문자가 있는 닉네임은 거부한다`(codePoint: Int) {
        val invisible = Character.toString(codePoint)

        assertInvalidInput { MemberFixture.create(nickname = invisible.repeat(2)) }
        assertInvalidInput { MemberFixture.create(nickname = "이${invisible}음") }
    }

    @ParameterizedTest
    @ValueSource(strings = ["\u200D\u200D", "가\u200D", "가 \u200D", "\uFE0F\uFE0F", "가\uFE0F"])
    fun `이모지 결합 문자는 닉네임 길이로 세지 않는다`(nickname: String) {
        assertInvalidInput { MemberFixture.create(nickname = nickname) }
    }

    @ParameterizedTest
    @ValueSource(strings = ["이 음", "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67", "이음\u2764\uFE0F"])
    fun `가운데 공백과 이모지는 닉네임에 쓸 수 있다`(nickname: String) {
        assertThat(MemberFixture.create(nickname = nickname).nickname).isEqualTo(nickname)
    }

    @Test
    fun `프로필 이미지는 없어도 된다`() {
        assertThat(MemberFixture.create(profileImage = null).profileImage).isNull()
    }

    @ParameterizedTest
    @ValueSource(
        strings = ["", "profile.png", "javascript:alert(1)", "ftp://example.com/a.png", "https://", "https://a b"],
    )
    fun `http 또는 https URL 이 아닌 프로필 이미지는 거부한다`(profileImage: String) {
        assertInvalidInput { MemberFixture.create(profileImage = profileImage) }
    }

    @Test
    fun `프로필 이미지 URL 은 2048자까지 허용한다`() {
        val longest = "https://example.com/".padEnd(2048, 'a')

        assertThat(MemberFixture.create(profileImage = longest).profileImage).isEqualTo(longest)
        assertInvalidInput { MemberFixture.create(profileImage = longest + "a") }
    }

    @Test
    fun `닉네임을 바꾸면 수정 시각도 바뀐다`() {
        val member = MemberFixture.create()

        member.changeNickname("새이름", LATER)

        assertThat(member.nickname).isEqualTo("새이름")
        assertThat(member.createdAt).isEqualTo(CREATED_AT)
        assertThat(member.updatedAt).isEqualTo(LATER)
    }

    @Test
    fun `잘못된 닉네임으로 바꾸면 기존 상태를 유지한다`() {
        val member = MemberFixture.create(nickname = "이음")

        assertInvalidInput { member.changeNickname("가", LATER) }

        assertThat(member.nickname).isEqualTo("이음")
        assertThat(member.updatedAt).isEqualTo(CREATED_AT)
    }

    @Test
    fun `탈퇴하면 상태가 바뀌고 개인정보를 비식별화한다`() {
        val member = MemberFixture.create()

        member.withdraw(LATER)

        assertThat(member.status).isEqualTo(MemberStatus.WITHDRAWN)
        assertThat(member.nickname).isEqualTo("탈퇴한 회원")
        assertThat(member.profileImage).isNull()
        assertThat(member.updatedAt).isEqualTo(LATER)
    }

    @Test
    fun `탈퇴한 회원은 닉네임을 바꿀 수 없다`() {
        val member = MemberFixture.create().apply { withdraw(LATER) }

        assertConflict { member.changeNickname("새이름", LATER) }

        assertThat(member.nickname).isEqualTo("탈퇴한 회원")
    }

    @Test
    fun `탈퇴한 회원은 다시 탈퇴할 수 없다`() {
        val member = MemberFixture.create().apply { withdraw(LATER) }

        assertConflict { member.withdraw(LATER) }
    }

    private fun assertInvalidInput(block: () -> Unit) {
        assertThat(assertThrows<BusinessException> { block() }.errorCode).isEqualTo(ErrorCode.INVALID_INPUT)
    }

    private fun assertConflict(block: () -> Unit) {
        assertThat(assertThrows<BusinessException> { block() }.errorCode).isEqualTo(ErrorCode.CONFLICT)
    }

    private companion object {
        const val IMAGE = "https://example.com/profile.png"
        val LATER: Instant = Instant.parse("2026-12-28T00:00:00Z")
    }
}
