# 일정 투표

## Context

지금은 모임을 만들고 사람을 초대할 수 있지만, 모임 안에서 정할 수 있는 것이 없다. `PRODUCT.md` 의 성공 기준은 "흩어진 의견이 약속 하나로 정해지면"이다. 참여자가 후보 일정을 올리고 투표하면 모임장이 하나를 확정하는 기능으로 이 기준에 처음 닿는다.

**사용자가 정한 것**
- 후보는 날짜와 선택 시간이다. 시간은 비워도 된다.
- 한 모임에 약속을 여러 개 둔다. 일정은 약속마다 정한다. 약속은 참여자 누구나 만들고, 만든 사람과 모임장만 바꾸거나 지운다.
- 참여자는 되는 후보를 모두 고른다.
- 모임장이 후보 하나를 확정한다. 지난 날짜는 확정할 수 없다(409).

**제안한 기본값** (승인할 때 함께 확인)
- 후보는 참여자 누구나 올린다. 후보 삭제는 올린 사람과 모임장만 한다.
- 누가 어디에 투표했는지 모임 안에서 공개한다.
- 확정하면 후보와 투표를 바꿀 수 없다(409). 모임장이 확정을 취소하면 다시 열린다.
- 모임을 나가거나 내보내진 회원의 표는 지운다. 그 회원이 올린 후보와 확정된 일정은 남긴다.
- 확정된 약속은 확정을 취소해야 지울 수 있다(409). 약속은 모임당 100개, 후보는 약속당 20개까지다. 오늘부터 1년 안의 날짜만 올릴 수 있고 같은 일정은 중복할 수 없다.
- 날짜와 시간은 한국 시간이다. "오늘"도 `Asia/Seoul` 로 판단한다.

**범위 밖:** 마감 시각, 자동 확정, 알림, 불참 표시, 장소 투표, 공통 투표 모듈. 투표 대상이 하나뿐이므로 지금 일반화하지 않는다.

## 시작 전

- PR #22(테스트 Fixture)가 `dev` 에 머지돼 있어야 한다. 새 테스트가 `fixture` 패키지를 쓴다. 머지는 사용자가 한다.
- 이슈를 API 와 화면 두 개로 만든다. 브랜치는 각각 `dev` 에서 `feat/<번호>-schedule-vote`, `feat/<번호>-schedule-vote-web` 이다. 화면은 API PR 이 머지된 뒤 시작한다.
- 이 계획을 `docs/plan-<번호>-schedule-vote.md` 로 옮겨 첫 커밋에 넣는다.

## PR 1: API (planning-service)

### 스키마: `V2__create_schedule_vote.sql`

- `meetups`: `id`, `gathering_id`(FK), `name`, `creator_id`, `created_at`
- `schedule_candidates`: `id`, `meetup_id`(FK), `event_date DATE`, `start_time TIME NULL`, `proposer_id`, `created_at`, `confirmed_at DATETIME(6) NULL`
- `schedule_votes`: `id`, `candidate_id`(FK), `member_id`, `voted_at`, UNIQUE(`candidate_id`, `member_id`)
- MySQL 의 UNIQUE 는 NULL 을 서로 다른 값으로 본다. 시간이 없는 후보의 중복은 모임 행을 잠근 뒤 코드로 막는다. "확정은 하나"도 같은 잠금으로 지킨다.

### API: `/api/gatherings/{gatheringId}/meetups`

| API | 설명 | 권한 |
|---|---|---|
| `GET` | 약속 목록. 확정된 날짜와 시간, 후보 수를 함께 준다 | 참여자 |
| `POST` `{name}` | 약속 만들기 | 참여자 |
| `PATCH /{meetupId}` `{name}`, `DELETE /{meetupId}` | 이름 변경, 삭제 | 만든 사람, 모임장 |

### API: `/api/gatherings/{gatheringId}/meetups/{meetupId}/schedule`

| API | 설명 | 권한 |
|---|---|---|
| `GET` | 후보, 투표한 회원 ID, 확정된 후보 ID 를 날짜순으로 조회 | 참여자 |
| `POST /candidates` | 후보 추가 `{date, startTime?}` | 참여자 |
| `DELETE /candidates/{candidateId}` | 후보와 그 표를 삭제 | 올린 사람, 모임장 |
| `PUT`, `DELETE /candidates/{candidateId}/votes/me` | 투표, 투표 취소. 여러 번 보내도 결과가 같다 | 참여자 |
| `PUT /confirmation` `{candidateId}`, `DELETE /confirmation` | 확정, 확정 취소 | 모임장 |

변경 API 는 모두 바뀐 일정 전체를 반환한다. 화면이 다시 조회하지 않아도 다른 사람의 표까지 최신이 된다. 비참여자는 404, 권한이 없는 참여자는 403, 다른 모임의 약속과 다른 약속의 후보는 404 다.

### 코드

- `domain/meetup`, `MeetupUseCase`, `MeetupRepository`, `MeetupService`: 약속. 이름 규칙은 모임과 함께 `domain/text/DisplayText` 를 쓴다.
- `domain/schedule`: `Schedule`(한 약속의 후보 전체. 중복, 개수, 확정 상태 규칙), `ScheduleCandidate`. 도메인은 "오늘" 날짜를 인자로 받는다.
- `application`: `ScheduleUseCase` 입력 포트, `ScheduleRepository` 출력 포트, `ScheduleService`. 변경 메서드는 ADR 0010 대로 `READ_COMMITTED` 에서 모임 행을 먼저 잠근다.
- `GatheringService` 의 `lockAsOwner`, `lockAsParticipant`, `requireParticipant` 를 `application/service/GatheringAccess` 로 옮겨 두 서비스가 함께 쓴다. 동작은 바꾸지 않는다.
- `GatheringService` 수정: `delete` 는 표, 후보, 약속을 참여자보다 먼저 지운다. `leave` 와 `removeParticipant` 는 모든 약속에서 그 회원의 표를 지운다.
- `adapter`: `input/web/schedule`, `output/persistence/schedule`. 기존 `gathering` 패키지의 형태를 따른다.
- `SecurityConfig.kt` 의 CORS 허용 메서드에 `PUT` 을 추가한다. 지금은 없어서 브라우저 요청이 막힌다.
- **주의:** `hibernate.jdbc.time_zone: UTC` 때문에 `LocalTime` 이 JVM 시간대만큼 밀릴 수 있다. 영속성 테스트를 먼저 써서 확인하고, 밀리면 매핑을 고친다.

### 문서

- ADR 0011 "일정 투표와 확정": 후보 단위, 복수 선택, 모임장 확정, 한국 시간 기준. 대안은 마감 시각 자동 확정, 가능/애매/불가, 하나만 선택이다.
- README: 현재 상태, 일정 API 표, 다음 단계

## PR 2: 화면 (frontend)

아래는 모임에 일정이 하나일 때의 구성이다. 약속 목록과 약속 화면에 맞게 다시 계획한다.

모임 화면에서 설명과 초대 링크 사이에 "일정" 영역을 넣는다.

```
일정                                   [후보 올리기]
되는 날을 모두 골라 주세요.
 [v] 1월 16일 (토) 오후 7:00   4명   민지, 준호 외 2명
 [ ] 1월 17일 (일)             2명   서연, 준호
                                    [확정] [삭제]   <- 권한이 있을 때만

확정한 뒤:
1월 16일 (토) 오후 7:00 에 만나요.        [확정 취소]
```

- `api/schedule.ts`, `schedule.ts`(날짜 표시와 입력 검사), `components/ScheduleSection.tsx`, `components/ScheduleCandidateDialog.tsx` 를 추가하고 `pages/Gathering.tsx` 에 연결한다.
- 체크하면 바로 저장한다. 실패하면 이전 상태로 되돌리고 이유를 알린다. 저장하는 동안 그 줄을 잠근다.
- 날짜와 시간은 브라우저 기본 입력칸을 쓴다. 날짜 라이브러리는 넣지 않는다.
- 확정, 확정 취소, 후보 삭제는 `ConfirmDialog` 로 결과를 먼저 알린다.
- 재사용: `useLoad`, `Pending`, `Dialog`, `fetchMember`(닉네임 캐시), `authFetch`, `unwrap`.
- 초대 링크의 "복사"가 이 화면의 주 버튼이므로 새 버튼은 모두 `.button.quiet` 다.
- `Landing.tsx` 의 준비 중 문구에서 일정 투표는 된다고 밝힌다. `PRODUCT.md`, `DESIGN.md`, `README.md` 도 맞춘다.

## 검증

테스트를 먼저 쓴다.

- **도메인·서비스:** 지난 날짜, 1년 초과, 중복(시간 없는 후보 포함), 21번째 후보, 확정 후 변경 409, 확정 취소 후 재투표, 권한별 403·404, 두 번 투표해도 표 하나
- **영속성(Testcontainers):** JVM 시간대가 `Asia/Seoul` 과 `UTC` 일 때 모두 `19:00` 이 그대로 저장되고 조회되는지, 표가 있는 모임의 삭제
- **동시성:** 같은 일정을 동시에 추가하면 하나만 성공한다. 서로 다른 후보를 동시에 확정해도 확정은 하나다
- **API:** 응답 형식, `PUT` 의 CORS 사전 요청
- **회귀:** 기존 모임 테스트 전부 통과. 나간 회원의 표가 사라진다
- **명령:** `./gradlew build`(planning-service), `bash .claude/skills/ieum-check/check.sh`, `npm run lint && npm test && npm run build`(frontend)
- **실제 화면:** `docker compose up -d --build` 뒤 두 회원으로 후보 추가 → 투표 → 확정 → 취소 → 나가기를 Playwright 로 확인한다. 휴대폰 너비도 본다. 네이버 로그인이 필요한 단계는 사용자에게 요청한다.

각 PR 은 로컬 커밋까지 진행한다. 푸시와 PR 생성은 사용자 확인을 받은 뒤 한다.
