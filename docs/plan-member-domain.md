# Member 도메인과 기본 회원 관리 기능

## Context

`member-service` 에는 Health API, 공통 응답·예외, Flyway, ArchUnit 만 있고 비즈니스 코드와 테이블이 없다. 네이버 로그인을 붙이기 전에 회원의 생성·조회·닉네임 변경·탈퇴를 먼저 안정화한다. OAuth 인증, JWT, Redis, FCM, Outbox 는 범위 밖이다.

### 사용자가 정한 것
- **탈퇴**: OAuth 연결을 삭제하고 닉네임·프로필 이미지를 비식별화한다. 재가입하면 새 회원 ID 를 받는다.
- **임시 식별**: 회원 생성과 `/me` API 는 `local`·`test` 프로필에서만 등록한다.
- **경로**: 요청서대로 `/api/members` 를 쓴다.

### 요청서와 저장소가 어긋나는 부분

| 발견 | 처리 |
|---|---|
| 기술 스택에 Spring Security 가 있지만 실제 의존성에는 없다 | 추가하지 않는다. 인증 단계에서 넣는다 |
| MockK 가 없다. `ieum-check` 는 두 서비스의 `build.gradle.kts` 가 같아야 통과한다 | 추가하지 않는다. Output Port 를 구현한 인메모리 Fake 를 쓴다 |
| `application.yml`, 공통 예외, `ArchitectureTest` 도 두 서비스가 같아야 한다 | 모두 수정하지 않는다. 기존 `ErrorCode` 3종으로 충분하다 |
| 요청한 ArchUnit 규칙 4개를 기존 `ArchitectureTest` 가 이미 검사한다 | 새 규칙을 만들지 않는다. 이제 실제 코드가 검사 대상이 된다 |
| DB 기본 collation 이 대소문자를 구분하지 않는다 | `provider_user_id` 만 `utf8mb4_0900_bin` 으로 지정한다. 아니면 `Abc` 와 `abc` 가 같은 계정이 된다 |

## 설계

경로 기준은 `services/member-service/src/main/kotlin/com/ieum/member/` 다.

### Domain: `domain/member/`
- `Member`: 생성은 `create(...)`, DB 복원은 `restore(...)` 로만 한다. 상태는 `changeNickname`, `withdraw` 로만 바뀐다. 시각은 인자로 받는다.
  - 닉네임: 앞뒤 공백을 제거하고 2~20자, 제어 문자 금지. **중복은 허용한다.**
  - 프로필 이미지: 선택값. `http`/`https` URL, 최대 2048자.
  - 탈퇴: `WITHDRAWN`, 닉네임 `탈퇴한 회원`, 이미지 `null`. 탈퇴한 회원의 변경·재탈퇴는 `CONFLICT`.
- `MemberStatus`: `ACTIVE`, `WITHDRAWN`
- `OAuthProvider`: `NAVER` 만 둔다. 제공자를 추가할 때 enum 값만 늘린다.
- `OAuthIdentity(provider, providerUserId)`: 외부 계정의 동일성을 정하는 값 객체. 빈 값과 255자 초과를 거부하고 대소문자를 구분한다.
- `MemberOAuthAccount`: `id`, `memberId`, `identity`, `createdAt`. `Member` 는 계정 목록을 갖지 않는다.
- `DuplicateOAuthAccountException`: `BusinessException(CONFLICT)` 를 상속한다. 서비스와 영속성 어댑터가 함께 쓴다.

### Application
- `port/input`: `RegisterMemberUseCase`, `GetMemberUseCase`(ID, OAuth 계정), `ChangeNicknameUseCase`, `WithdrawMemberUseCase`
- `port/output`: `MemberRepository`, `MemberOAuthAccountRepository`
- `service/MemberService`: 네 Input Port 를 구현한다. 변경은 `@Transactional`, 조회는 `readOnly = true` 다.
  - 생성: 중복 확인 → 회원 저장 → OAuth 계정 저장. 하나라도 실패하면 모두 롤백한다.
  - 탈퇴: 회원 저장 → OAuth 계정 삭제를 한 트랜잭션으로 처리한다.
  - 시각은 주입한 `Clock` 에서 얻고 마이크로초로 자른다. DB 의 `DATETIME(6)` 과 값을 맞추기 위해서다.
- `config/ClockConfig`: UTC `Clock` 빈

### Persistence: `adapter/output/persistence/member/`
- `MemberJpaEntity`, `MemberOAuthAccountJpaEntity`, 각 Spring Data Repository, Output Port 를 구현한 Adapter. 변환은 Adapter 패키지 안에서만 한다.
- `saveAndFlush` 로 제약 위반을 Adapter 안에서 드러낸다. OAuth Unique 위반만 `DuplicateOAuthAccountException` 으로 바꾸고 다른 무결성 오류는 그대로 던진다. 동시 가입도 500 이 아닌 409 가 된다.
- `MemberJpaEntity` 에 `@Version` 을 둔다. 없으면 탈퇴와 동시에 실행된 닉네임 변경이 회원을 `ACTIVE` 로 되돌릴 수 있다. 충돌은 `CONFLICT` 로 바꾼다. `version` 은 도메인에 노출하지 않는다.
- enum 은 `VARCHAR` 로 매핑을 고정한다. Hibernate 가 MySQL `ENUM` 을 기대하면 `ddl-auto: validate` 가 기동을 막는다.

### `db/migration/V1__create_member.sql`

| 테이블 | 컬럼 | 제약 |
|---|---|---|
| `members` | `id` BIGINT AI, `nickname` VARCHAR(20), `profile_image` VARCHAR(2048) NULL, `status` VARCHAR(20), `version` BIGINT, `created_at`·`updated_at` DATETIME(6) | PK |
| `member_oauth_accounts` | `id` BIGINT AI, `member_id` BIGINT, `provider` VARCHAR(20), `provider_user_id` VARCHAR(255) `utf8mb4_0900_bin`, `created_at` DATETIME(6) | PK, `uk_member_oauth_accounts_provider_user (provider, provider_user_id)`, `member_id` 인덱스와 FK |

### API: `adapter/input/web/member/`

| API | 성공 | 실패 | 등록 프로필 |
|---|---|---|---|
| `POST /api/members` `{nickname, profileImage?, provider, providerUserId}` | 201 + `Location` | 400, 409 | local, test |
| `GET /api/members/{memberId}` | 200 | 400, 404 | 전체 |
| `PATCH /api/members/me` `{nickname}` | 200 | 400, 404, 409 | local, test |
| `DELETE /api/members/me` | 204 | 400, 404, 409 | local, test |

- `MemberController` 는 조회만, `@Profile("local", "test")` 를 붙인 `TemporaryMemberController` 는 나머지를 맡는다. `/me` 는 `X-Temporary-Member-Id` 헤더로 회원을 식별하고, Swagger 설명에 "인증이 아니다"라고 쓴다.
- 다른 프로필에서 `POST` 는 404 다. `/me` 는 `GET /{memberId}` 와 경로가 겹쳐 405 다. 어느 쪽도 실행되지 않는다.
- 탈퇴한 회원의 `GET` 은 200 과 비식별화된 정보를 반환한다. 지난 모임의 참여자를 표시할 때 필요하다.
- 본문이 있는 응답은 기존 `ApiResponse` 를 쓴다. 응답에 `providerUserId` 를 넣지 않는다.
- OAuth 계정 조회는 유스케이스만 만들고 HTTP 로 열지 않는다.

## 설계 이유

- **Member 와 MemberOAuthAccount 분리**: 회원은 서비스 안의 사용자이고 OAuth 계정은 로그인 수단이다. 수명과 개수가 다르다. 로그인 수단을 늘리거나 지워도 회원 ID 는 그대로다.
- **Domain Model 과 JPA Entity 분리**: `@Version`, 기본 생성자, 컬럼 매핑이 비즈니스 규칙에 섞이지 않는다. DB 없이 규칙을 테스트할 수 있다. 대가는 변환 코드다.
- **Repository 인터페이스를 Output Port 에 배치**: 필요한 저장 기능은 유스케이스가 정하고 Adapter 가 구현한다. 그래서 의존성이 안쪽을 향하고 테스트에서 Fake 로 바꿀 수 있다.
- **트랜잭션을 Application Service 에서 관리**: "회원 + OAuth 계정 저장"의 원자성은 유스케이스 단위다. Controller 는 HTTP 만, Adapter 는 저장 하나만 안다.
- **네이버 OAuth·JWT 추가 시 이점**: 네이버 호출은 `adapter/output/external` 에 추가하고, 로그인은 기존 OAuth 계정 조회와 회원 생성을 재사용한다. JWT 를 넣으면 임시 Controller 의 식별 방식만 바꾼다. 도메인과 회원 유스케이스는 유지된다.

## 작업 순서

각 단계는 실패하는 테스트를 먼저 쓰고 구현한다.

1. 최신 `origin/dev` 에서 `feat/member-domain` 브랜치를 만들고 이 계획을 `docs/plan-member-domain.md` 로 저장한다.
2. Domain 과 단위 테스트
3. Port, `MemberService`, Fake 기반 테스트
4. `V1` 마이그레이션, Entity, Adapter, 영속성 테스트
5. Controller, DTO, API 테스트
6. 문서: `docs/adr/0005-temporary-member-identification.md` 와 ADR 목록(인증 방식 변경은 ADR 필수), README 의 현재 상태·회원 API·탈퇴 정책·다음 단계
7. 전체 검증 후 단계별로 로컬 커밋한다. **이슈 생성, 푸시, PR 은 결과를 보여 준 뒤 확인받고 한다.**

코드가 생긴 패키지의 `.gitkeep` 은 지운다. 새 Spring·Hibernate API 는 구현 전에 Context7 로 확인한다.

## 테스트

- **Domain**: 정상 생성, 닉네임 경계값(1·2·20·21자, 공백, 제어 문자), 탈퇴 비식별화, 탈퇴 후 변경·재탈퇴 거부, `OAuthIdentity` 동일성과 대소문자 구분
- **Application**: 생성 성공, 중복 OAuth 실패, 없는 회원 조회, OAuth 계정 조회, 닉네임 변경, 탈퇴 시 연결 삭제, 재가입 시 새 ID
- **Persistence**(기존 `@IntegrationTest`, MySQL 8.4): 저장·조회, 시각 왕복, Unique 위반 변환, 대소문자가 다른 ID 허용, 한 회원의 여러 계정, 낙관적 잠금 충돌
- **API**: 네 API 의 성공·실패 상태와 응답 형식, 동시 가입 시 한 건만 성공하고 고아 회원이 남지 않음, `local`·`test` 가 아닐 때 임시 API 미등록
- **Architecture**: 기존 `ArchitectureTest` 를 그대로 실행

## 검증

1. `services/member-service` 에서 `./gradlew clean build`: 테스트, ArchUnit, ktlint
2. `services/planning-service` 에서 `./gradlew build`, 그리고 `git diff origin/dev -- services/planning-service` 가 비어 있는지 확인
3. `bash .claude/skills/ieum-check/check.sh`
4. 별도 Compose 프로젝트 이름과 포트로 전체 환경을 띄운다. 실행 중인 IEUM·orgtalk 컨테이너와 볼륨은 건드리지 않는다. `ieum/member-service:local` 이미지 태그는 새 빌드로 바뀐다.
   - `flyway_schema_history` 에 V1 성공이 기록된다.
   - `curl` 로 생성 → 조회 → 닉네임 변경 → 탈퇴 → 조회(비식별화) → 같은 계정 재가입(새 ID) → 중복 가입(409) 을 확인한다.
   - 확인이 끝나면 이 검증용 프로젝트만 볼륨까지 지운다.
