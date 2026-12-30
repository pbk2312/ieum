# 모임과 참여자 관리

## Context

`planning-service` 에는 인증과 Health API 만 있고 비즈니스 코드와 테이블이 없다. 장소, 코스, 일정, 투표는 모두 "어느 모임의, 누가"를 알아야 한다. 그래서 **모임과 참여자**를 먼저 만든다. 이 PR 이 끝나면 로그인한 회원이 모임을 만들고, 초대 링크로 사람을 부르고, 참여자를 관리할 수 있다.

## 정한 것

| 항목 | 결정 | 이유 |
|---|---|---|
| 범위 | 백엔드의 모임과 참여자만. 장소·투표·화면은 다음 PR | 리뷰할 수 있는 크기 |
| 참여 방법 | 초대 링크. 링크를 아는 로그인 회원은 승인 없이 바로 참여 | 친구, 동호회, 커플 모임에 검색이나 승인은 과하다 |
| 링크 공유 | 참여자 누구나 볼 수 있다. 재발급은 모임장만 | 초대는 쉽게, 회수는 한 사람이 |
| 링크 만료 | 없다. 재발급하면 이전 링크는 바로 무효 | 규칙이 단순하다 |
| 역할 | 모임장 1명과 참여자. 만든 사람이 모임장 | |
| 모임장 권한 | 정보 수정, 삭제, 내보내기, 링크 재발급 | |
| 내보내기 | 링크도 함께 재발급한다 | 옛 링크로 바로 돌아오는 것을 막는다 |
| 모임장 나가기 | 409. 모임을 삭제해야 한다. 위임은 다음에 만든다 | 모임장 없는 모임을 만들지 않는다 |
| 정원 | 모임장 포함 30명 | 무제한 참여를 막는다. 상수 하나로 바꿀 수 있다 |
| 삭제 | 참여자까지 실제로 지운다. 되돌릴 수 없다 | 아직 보존할 투표나 일정이 없다 |

## 설계

경로 기준은 `services/planning-service/src/main/kotlin/com/ieum/planning/` 다. 구조와 이름은 `member-service` 의 회원 도메인을 따른다.

### Domain: `domain/gathering/`
- `Gathering`: `create`, `restore`, 읽기 전용 속성. 규칙은 이 클래스가 갖는다.
  - 이름: 앞뒤 공백 제거, 2~30자. 제어 문자와 보이지 않는 문자 금지. `Member.normalizeNickname` 의 검사를 옮긴다. ADR 0003 에 따라 공통 모듈은 만들지 않는다.
  - 설명: 선택값, 최대 500자. 줄바꿈은 허용하고 빈 문자열은 `null` 로 바꾼다.
  - 메서드: `changeDetails`, `reissueInviteCode`, `requireOwner`(403), `requireCanJoin(현재 인원)`(409), `requireCanLeave`(409)
- `GatheringParticipant(gatheringId, memberId, joinedAt)`: 모임장도 한 행을 갖는다. 역할 컬럼은 두지 않는다. 모임장은 `Gathering.ownerId` 하나로만 정한다.
- `InviteCode`: `SecureRandom` 16바이트의 base64url 22자. 요청 제한이 아직 없으므로 추측할 수 없는 길이로 한다.

### Application
- `port/input`: `CreateGatheringUseCase`, `GetGatheringUseCase`(내 목록, 상세), `ManageGatheringUseCase`(수정, 삭제, 링크 재발급, 내보내기), `JoinGatheringUseCase`(미리보기, 참여, 나가기)
- `port/output`: `GatheringRepository`(잠금 조회 `findByIdForUpdate` 포함), `GatheringParticipantRepository`
- `service/GatheringService`: 트랜잭션 경계. 시각은 `Clock` 에서 얻어 마이크로초로 자른다. `ClockConfig` 는 `member-service` 의 것을 옮긴다.

### 동시성
- 모임을 바꾸는 모든 유스케이스는 모임 행을 **ID 로** `SELECT ... FOR UPDATE` 해서 잠근다. 그 뒤 인원과 권한을 확인한다.
- 정원 초과, 참여와 삭제의 겹침, 재발급과 옛 링크 참여의 겹침을 이 규칙 하나로 막는다. 잠금은 항상 모임 → 참여자 순서다.
- 초대 코드로는 잠그지 않는다. 코드 인덱스를 먼저 잠그면 모임 행을 먼저 잠그는 재발급과 교착 상태가 된다. 코드로 ID 만 조회하고, 잠근 뒤 코드가 그대로인지 다시 확인한다.
- 이 트랜잭션은 `READ_COMMITTED` 로 실행한다. MySQL 기본값인 REPEATABLE READ 는 잠그기 전의 스냅샷으로 인원을 센다.
- 모든 변경이 잠금을 거치므로 `@Version` 은 두지 않는다. Unique 제약은 마지막 방어선이다.

### 스키마: `db/migration/V1__create_gathering.sql`

| 테이블 | 컬럼 | 제약 |
|---|---|---|
| `gatherings` | `id` BIGINT AI, `name` VARCHAR(30), `description` VARCHAR(500) NULL, `owner_id` BIGINT, `invite_code` VARCHAR(22) `utf8mb4_0900_bin`, `created_at`·`updated_at` DATETIME(6) | PK, `uk_gatherings_invite_code` |
| `gathering_participants` | `id` BIGINT AI, `gathering_id` BIGINT, `member_id` BIGINT, `joined_at` DATETIME(6) | PK, `uk_gathering_participants_gathering_member`, `member_id` 인덱스, `gathering_id` FK |

회원 ID 는 다른 서비스의 값이므로 FK 를 걸지 않는다. 초대 코드는 대소문자를 구분해야 하므로 collation 을 지정한다.

### API: `adapter/input/web/gathering/`

모두 Access Token 이 필요하다. `SecurityConfig` 는 바꾸지 않는다.

| API | 권한 | 성공 | 주요 실패 |
|---|---|---|---|
| `POST /api/gatherings` `{name, description?}` | 회원 | 201 + `Location` | 400 |
| `GET /api/gatherings` | 회원 | 200, 내가 참여한 모임과 인원수, 최신순 | |
| `GET /api/gatherings/{id}` | 참여자 | 200, 참여자 목록과 초대 코드 포함 | 404 |
| `PATCH /api/gatherings/{id}` `{name?, description?}` | 모임장 | 200 | 400, 403, 404 |
| `DELETE /api/gatherings/{id}` | 모임장 | 204 | 403, 404 |
| `POST /api/gatherings/{id}/invite-code` | 모임장 | 200, 새 코드 | 403, 404 |
| `DELETE /api/gatherings/{id}/participants/me` | 참여자 | 204 | 404, 409(모임장) |
| `DELETE /api/gatherings/{id}/participants/{memberId}` | 모임장 | 204 | 403, 404, 409(자기 자신) |
| `GET /api/gathering-invites/{code}` | 회원 | 200, 이름·인원·정원·참여 여부. 모임 ID 는 참여자에게만 | 404 |
| `POST /api/gathering-invites/{code}/join` | 회원 | 200, 모임 상세 | 404, 409(정원) |

- 참여하지 않은 모임은 403 이 아니라 404 다. ID 로 모임이 있는지 알아낼 수 없어야 한다.
- 이미 참여한 모임에 다시 참여하면 200 과 현재 상태를 준다. 정원이 찼어도 같다.
- `PATCH` 에서 빠졌거나 `null` 인 값은 그대로 둔다. 설명을 지우려면 빈 문자열을 보낸다.
- 참여자는 `memberId`, `owner`, `joinedAt` 만 준다. 닉네임은 화면이 공개된 `GET /api/members/{memberId}` 로 조회한다. 그래서 아직 정하지 않은 서비스 간 인증이 이번에 필요 없다.
- 토큰의 회원 ID 는 `adapter/input/web/auth/` 의 `Jwt.memberId()` 확장 함수 하나로 읽는다.

### 두 서비스의 공통 코드
`ErrorCode` 에 `FORBIDDEN` 을 추가하고 `GlobalExceptionHandler` 에서 403 으로 바꾼다. 두 파일과 `GlobalExceptionHandlerTest` 를 **두 서비스에서 똑같이** 고친다. 한쪽만 고치면 `ieum-check` 가 실패한다.

### 알고 남기는 한계
- 모임장이 서비스를 탈퇴하면 모임장 없는 모임이 된다. `planning-service` 는 탈퇴를 알 수 없다. 참여자는 나갈 수 있지만 수정과 삭제는 못 한다. 위임과 탈퇴 알림을 만들 때 푼다.
- 탈퇴한 참여자도 정원을 차지한다. 모임장이 내보낼 수 있다.
- 참여자 30명의 닉네임은 조회 30번이 필요하다. 화면을 만들 때 묶음 조회 API 를 검토한다.
- 회원당 모임 수에 상한이 없고 내 모임 목록에 페이징이 없다. 모임이 많은 회원은 응답이 커진다.

## 작업 순서

각 단계는 실패하는 테스트를 먼저 쓴다. Spring Data 잠금 API 는 구현 전에 Context7 로 확인한다.

1. 이슈 "모임과 참여자 관리"를 `enhancement` 라벨로 만든다. 최신 `origin/dev` 에서 `feat/<번호>-gathering` 브랜치를 만들고 이 계획을 `docs/plan-<번호>-gathering.md` 로 저장한다.
2. `README.md` 의 기술 스택 버전을 #6 에 맞춘다(별도 커밋).
3. 공통 `FORBIDDEN`
4. Domain
5. Port, `GatheringService`, 인메모리 Fake 테스트
6. V1, Entity, Adapter, 영속성 테스트
7. Controller, DTO, API 테스트
8. ADR 0010 "모임 참여와 권한": 초대 링크, 비참여자 404, 잠금 규칙. README 에 모임 API, 현재 상태, 다음 단계 갱신
9. 전체 검증 뒤 단계별로 로컬 커밋한다. **푸시와 PR 은 결과를 보여 준 뒤 확인받고 한다.**

코드가 생긴 폴더의 `.gitkeep` 은 지운다. 미추적 파일(`impeccable` 등)은 건드리지 않는다.

## 테스트

- **Domain**: 이름과 설명의 경계값, 보이지 않는 문자, 모임장 확인, 정원 29·30명, 모임장 나가기 거부, 코드 형식
- **Application**: 만들면 모임장이 참여자가 됨, 중복 참여, 옛 코드 거부, 내보내면 코드가 바뀜, 비참여자 404 와 참여자 403 의 구분
- **Persistence**: 시각 왕복, 대소문자가 다른 코드 구분, Unique 제약, 목록 정렬과 인원수
- **API**: 위 표의 모든 성공과 실패, 토큰 없음 401
- **동시성**(실제 MySQL): 한 자리 남은 모임에 두 명이 동시에 참여하면 한 명만 성공. 같은 회원의 동시 참여는 둘 다 200 이고 행은 하나

## 검증

1. 두 서비스에서 각각 `./gradlew clean build`
2. `bash .claude/skills/ieum-check/check.sh`
3. 별도 Compose 프로젝트 이름과 포트로 띄운다. 실행 중인 IEUM·orgtalk 컨테이너와 볼륨은 건드리지 않는다. 시험용 회원 둘로 만들기 → 미리보기 → 참여 → 내보내기 → 옛 링크 404 → 삭제를 `curl` 로 확인한다. 토큰과 키는 출력하지 않는다. 끝나면 이 검증용 프로젝트만 볼륨까지 지운다.

## 다음 PR

모임 화면 → 장소 → 투표 → 일정 → 코스 → AI 추천 순서를 제안한다. 모임장 위임은 화면과 함께 넣는다.
