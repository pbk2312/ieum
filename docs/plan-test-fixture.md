# Test Fixture 구조 도입

## Context

테스트마다 `private fun create(...)` 와 기본값을 따로 두고 있다. Fake Repository 는 이미 있지만 `application/service` 테스트 패키지 안에 있어 재사용 대상임이 드러나지 않는다. `TokenProvider` 대역은 두 테스트에 중복돼 있다.

기본값과 대역을 한곳에 모아, 테스트에는 그 테스트에 중요한 값만 남긴다. 프로덕션 코드와 Gradle 설정은 바꾸지 않는다.

## 확인한 제약

- **`support/` 에는 둘 수 없다.** `ieum-check` 의 `check.sh` 가 두 서비스의 `support/` 를 같은 내용으로 강제하고, CI 필수 검사다. 도메인별 Fixture 를 넣으면 실패한다.
- **공통 모듈은 두지 않는다** (ADR 0003). Fixture 도 서비스마다 둔다.
- `Member`, `Gathering` 의 생성자는 private 이다. `create` 는 검증하고, `restore` 는 검증하지 않는다.

## 패키지 구조

```
services/planning-service/src/test/kotlin/com/ieum/planning/fixture/
├── GatheringFixture.kt       신규
└── FakeRepositories.kt       application/service 에서 이동
services/member-service/src/test/kotlin/com/ieum/member/fixture/
├── MemberFixture.kt          신규
├── FakeRepositories.kt       application/service 에서 이동
└── FakeTokenProvider.kt      신규 (중복된 익명 객체 2개를 대체)
```

## 설계

Kotlin 기본 인자를 쓰는 `object` 로 만든다. 빌더, 랜덤 값 라이브러리, `java-test-fixtures` 플러그인은 현재 규모에 필요 없다.

```kotlin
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

object MemberFixture {
    val CREATED_AT: Instant = Instant.parse("2026-12-27T00:00:00Z")

    fun create(
        nickname: String = "이음",
        profileImage: String? = "https://example.com/profile.png",
        now: Instant = CREATED_AT,
    ): Member = Member.create(nickname, profileImage, now)

    /** ID 가 필요한 테스트용. restore 는 검증하지 않으므로 create 를 먼저 거친다. */
    fun createWithId(id: Long = 1L, /* create 와 같은 인자 */): Member
}
```

- **규칙 준수**: 항상 도메인의 `create` 를 거친다. 잘못된 값을 넘기면 `BusinessException` 이 그대로 난다.
- **상태 변경**: 탈퇴 회원은 `MemberFixture.create().apply { withdraw(LATER) }` 처럼 도메인 메서드로 만든다. 상태를 직접 받는 인자는 두지 않는다.
- **선택 값의 기본값은 null 이 아니다**: null 이면 "탈퇴하면 이미지를 지운다", "설명을 비운다" 테스트가 아무것도 검증하지 못한다.
- **Fake 의 동작은 바꾸지 않는다**: 복사본 반환, 중복·외래 키 검사를 유지한다.
- **만들지 않는 것**: `GatheringParticipant`(값 3개짜리 data class), `RefreshToken`(테스트가 서비스로 발급), `OAuthIdentity`. `StubOAuthClient` 와 `MutableClock` 은 사용처가 하나라 그대로 둔다.

## 적용 (사용 예시를 겸함)

| 테스트 | 변경 |
|---|---|
| `GatheringTest`, `MemberTest` | private `create` 를 Fixture 로 교체. 검증 실패 테스트도 Fixture 를 거친다 |
| `GatheringPersistenceTest`, `MemberPersistenceTest` | 저장 헬퍼를 `save(XxxFixture.create(now = NOW))` 로 교체. 마이크로초 정밀도를 보는 `NOW` 는 유지 |
| `AuthTokenServiceTest` | `MemberFixture`, `FakeTokenProvider` 사용 |
| `OAuthLoginServiceTest` | `FakeTokenProvider` 사용, import 변경 |
| `TemporaryMemberApiProfileTest` | `Member.restore(...)` 를 `createWithId()` 로 교체 |
| `GatheringServiceTest`, `MemberServiceTest` | Fake 의 import 만 변경 |

그대로 두는 것:
- 생성 자체와 저장 왕복을 검증하는 테스트는 `Gathering.create(...)`, `Member.create(...)` 를 직접 호출한다. 입력값이 테스트에 보여야 한다.
- `GatheringServiceTest.create` 는 `service.create` 를 계속 쓴다. 모임만 Fake 에 저장하면 모임장이 참여자가 아닌 상태가 된다.

## 작업 순서

1. `dev` 에서 `test/fixture` 브랜치를 만든다. 기존 미추적 파일은 건드리지 않는다.
2. 이 계획을 `docs/plan-test-fixture.md` 에 저장한다.
3. planning-service 에 적용하고 테스트한다.
4. member-service 에 적용하고 테스트한다.
5. 커밋과 푸시는 하지 않고 결과를 보고한다.

## 검증

- 변경 전후로 각 서비스에서 `./gradlew build` (ktlint 와 전체 테스트, Testcontainers 때문에 Docker 필요)를 실행하고 테스트 수가 같은지 비교한다.
- `bash .claude/skills/ieum-check/check.sh` 가 통과하는지 확인한다.
- `git diff --stat -- 'services/*/src/main' 'services/*/build.gradle.kts'` 가 비어 있는지 확인한다.
