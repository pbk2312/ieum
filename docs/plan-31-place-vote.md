# 장소 투표 (#31, #32)

## Context

약속의 날짜는 투표로 정할 수 있지만 장소는 정할 수 없다. 서비스의 목적은 "날짜와 장소를 함께 정하기"이므로 장소 투표가 다음 기능이다. 끝나면 참여자가 약속마다 장소를 올리고 투표하며, 모임장이 한 곳을 확정한다.

**사용자가 정한 것**
- 다음 작업은 장소와 장소 투표다.
- 이름은 직접 쓰고, 위치는 네이버 지도 링크로 붙인다.

**검색 API 를 쓰지 않는 이유**
- 네이버 검색 결과의 서버 보관이 이력 조회 목적 최대 21일로 제한된다는 약관 문구를 검색 결과에서 확인했다. 약관 전문과 지역 검색 적용 여부는 확인하지 못했다.
- 후보는 21일보다 오래 남아야 한다. 카카오도 비슷한 제한이 있다는 데브톡 답변이 있다.

**제안한 기본값** (승인할 때 함께 확인)
- 이름은 1~50자로 필수다. 네이버 지도 링크와 메모(100자 이하)는 선택이다.
- 권한은 일정과 같다. 올리기와 투표는 참여자 누구나, 삭제는 올린 사람과 모임장, 확정과 취소는 모임장만 한다.
- 가고 싶은 곳에 모두 투표한다. 누가 투표했는지 모임 안에서 공개한다. 후보는 약속당 20개까지다.
- 일정과 장소는 따로 확정한다. 순서는 상관없다.
- 둘 중 하나라도 확정된 약속은 삭제할 수 없다(409).
- 링크가 같거나, 둘 다 링크 없이 이름이 같으면 중복이다(409). 이름이 같아도 링크가 다르면 다른 지점으로 본다.

**범위 밖:** 앱 안의 검색과 지도, 좌표, 이동 거리, 링크 미리보기, 후보 수정, 코스, AI 추천.

## 접근 방식

| 방식 | 판단 |
|---|---|
| 일정과 같은 형태의 `place` 도메인을 따로 둔다 | **선택.** 일정 투표를 거의 건드리지 않는다. 투표 규칙이 두 곳에 생긴다 |
| 일정과 장소의 공통 투표 모듈 | 기존 테이블을 이전해야 한다. 중복, 정렬, 날짜 규칙이 달라 이득이 작다 |

화면의 요청 순서 처리는 내용이 같으므로 공통으로 쓴다.

## 시작 전

- PR #30 과는 독립적이다. 둘 다 `README.md` 를 고치므로 먼저 머지된 쪽에 맞춘다.
- API 와 화면 이슈를 하나씩 만든다. 각각 워크트리와 `feat/<번호>-place-vote`, `feat/<번호>-place-vote-web` 브랜치를 `origin/dev` 에서 만든다.
- 이 계획을 `docs/plan-<번호>-place-vote.md` 로 옮겨 첫 커밋에 넣는다.
- 화면 PR 은 API PR 이 `dev` 에 머지된 뒤 시작한다.

## PR 1: API (`services/planning-service`)

### 스키마: `V3__create_place_vote.sql`
- `place_candidates`: `id`, `meetup_id`(FK), `name VARCHAR(50)`, `map_url VARCHAR(500) NULL`, `memo VARCHAR(100) NULL`, `proposer_id`, `created_at`, `confirmed_at NULL`
- `place_votes`: `id`, `candidate_id`(FK), `member_id`, `voted_at`, UNIQUE(`candidate_id`, `member_id`)

### API: `/api/gatherings/{gatheringId}/meetups/{meetupId}/places`

| API | 설명 |
|---|---|
| `GET` | 후보를 올린 순서로, 투표한 회원 ID, 확정된 후보 ID |
| `POST /candidates` `{name, mapUrl?, memo?}` | 후보 추가 |
| `DELETE /candidates/{candidateId}` | 후보와 표 삭제 |
| `PUT`, `DELETE /candidates/{candidateId}/votes/me` | 투표, 취소 |
| `PUT /confirmation` `{candidateId}`, `DELETE /confirmation` | 확정, 취소 |

변경 API 는 장소 투표 전체를 반환한다. 403, 404, 409 기준은 일정 API 와 같다.

약속 목록 응답에는 `confirmedPlaceName` 을 더한다. 기존 필드는 바꾸지 않는다.

### 코드
- `domain/place`: `PlaceVote`(후보 전체의 규칙), `PlaceCandidate`, `MapLink`. 형태는 `domain/schedule` 을 따른다.
- `MapLink`: `https` 이고 호스트가 `naver.me`, `map.naver.com`, `m.map.naver.com`, `m.place.naver.com` 중 하나와 정확히 같아야 한다. 뒤의 두 곳은 휴대폰 브라우저에서 지도를 열면 이동하는 주소다. 사용자 정보와 포트가 있으면 거부한다. 서버는 링크에 절대 접속하지 않는다.
- `DisplayText`: `normalizeName` 의 길이 범위를 인자로 받게 한다. 기본값은 지금의 2~30자다. 이름과 메모에 같은 금지 문자 규칙을 쓴다.
- `PlaceUseCase`, `PlaceRepository`, `PlaceService`: 변경 메서드는 `GatheringAccess` 로 모임 행을 먼저 잠근다(`READ_COMMITTED`, ADR 0010).
- `adapter/input/web/place`, `adapter/output/persistence/place`: 기존 `schedule` 패키지의 형태를 따른다.
- `GatheringService`: 모임 삭제, 나가기, 내보내기에 장소 후보와 표의 정리를 더한다.
- `MeetupService`: 삭제할 때 장소 확정도 확인하고 후보와 표를 지운다.

### 문서
- ADR 0012 "장소는 직접 입력과 네이버 지도 링크로 받는다": 검색 API 를 쓰지 않은 이유, 허용 호스트, 일정과 따로 확정
- `README.md`: 현재 상태, 장소 API 표, 다음 단계

## PR 2: 화면 (`frontend`)

약속 화면의 일정 아래에 장소 영역을 둔다.

```
장소 투표                              [장소 올리기]
가고 싶은 곳을 모두 골라 주세요.
[v] 대림창고   가장 많아요       4명   [확정] [...]
    2층 자리 넓음
    네이버 지도에서 보기 ↗
    민지, 준호 외 2명

장소 올리기
  이름                [대림창고              ]
  네이버 지도 링크    [https://naver.me/...  ]  선택
  메모                [2층 자리 넓음         ]  선택
```

- `api/places.ts`, `place.ts`, `usePlaces.ts`, `components/PlaceSection.tsx`, `PlaceCandidateRow.tsx`, `PlaceCandidateDialog.tsx`, `ConfirmedPlace.tsx` 를 추가한다.
- 링크 칸에 공유 문구를 통째로 붙여도 그 안의 네이버 지도 주소만 남긴다.
- 지도 링크는 새 탭에서 열고 `rel="noopener noreferrer"` 를 붙인다.
- `scheduleQueue.ts` 는 응답 타입을 제네릭으로 바꿔 `voteQueue.ts` 로 옮긴다. `withPendingVotes` 도 함께 쓴다.
- `Turnout` 은 제목 ID 와 안내 문구를 인자로 받아 한 화면에 두 번 쓸 수 있게 한다.
- `Meetup.tsx`: 장소 조회의 404 도 모임 재조회로 처리한다. 약속 삭제는 두 큐의 저장이 끝난 뒤 보낸다.
- `gathering.ts` 의 `meetupActions`: 장소가 확정돼도 약속 삭제를 숨긴다.
- `MeetupSection.tsx`: 확정된 장소 이름을 약속 목록에 보인다.
- `VoterNames`, `Badge`, `Menu`, `Dialog`, `Field`, `ConfirmDialog`, `EmptyState`, `Pending` 을 재사용한다.
- `PRODUCT.md`, `DESIGN.md`, `README.md` 를 맞춘다. 소개 화면에는 실제로 되는 것만 쓴다.

## 작업 순서

동작 코드는 실패하는 테스트를 먼저 쓴다.

1. API: 도메인 → 스키마와 영속성 → 서비스 → 컨트롤러 → 삭제와 나가기 정리 → 문서
2. 화면: 공통 큐 분리(동작 변경 없음) → API 와 입력 검사 → 목록과 올리기 → 투표와 확정 → 문서
3. 단계별로 로컬 커밋한다. 푸시와 PR 생성은 결과를 보여 주고 확인받은 뒤 한다.

## 검증

- **도메인:** 이름과 메모 길이, 금지 문자, 21번째 후보, 중복 규칙, 확정 후 변경 409, 취소 후 재투표
- **링크:** `http`, `javascript:`, `naver.me.evil.com`, `https://naver.me@evil.com`, 포트가 붙은 주소를 거부
- **API·영속성(Testcontainers):** 권한별 403·404, 두 번 투표해도 표 하나, 표가 있는 모임과 약속의 삭제, 나간 회원의 표 삭제
- **동시성:** 같은 장소의 동시 추가는 하나만 성공, 서로 다른 후보를 동시에 확정해도 확정은 하나
- **회귀:** 기존 모임, 약속, 일정 테스트 전부 통과
- **명령:** `./gradlew build`(planning-service), `bash .claude/skills/ieum-check/check.sh`, `npm run lint && npm test && npm run build`(frontend)
- **실제 화면:** Docker 환경에서 두 회원으로 올리기 → 투표 → 확정 → 취소 → 내보내기를 Playwright 로 확인한다. 너비 360·768·1440, 키보드 조작, 콘솔 오류도 본다. 실제 네이버 로그인은 사용자가 확인한다.

## 알고 남기는 한계

- 좌표가 없어 앱 안의 지도와 이동 거리는 만들 수 없다. 코스를 설계할 때 다시 정한다.
- 링크가 실제로 그 장소를 가리키는지는 확인하지 않는다.
