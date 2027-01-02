# IEUM (이음)

[![CI](https://github.com/pbk2312/ieum/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/pbk2312/ieum/actions/workflows/ci.yml)

> 사람과 장소를 잇다.

여러 사람이 모임을 만들고, 갈 장소와 코스를 직접 올리거나 AI 추천을 참고하고, 투표로 장소와 일정을 정하는 서비스다. 백엔드는 `services/`, 프론트엔드는 `frontend/` 에 있다.
현재는 네이버 로그인, 회원 조회·닉네임 변경·탈퇴, 모임과 참여자 관리, 약속과 일정 투표 기능이 있다. 장소 투표는 API 만 있고 화면은 아직 없다. 코스와 AI 추천 기능은 아직 없다.

## 서비스

| 서비스 | 책임 | 포트 | 데이터베이스 |
|---|---|---|---|
| member-service | 회원, 인증, 사용자 정보 | 8081 | `ieum_member` |
| planning-service | 모임과 참여자, 장소, 코스, 일정, 투표 | 8082 | `ieum_planning` |

## 기술 스택

| 항목 | 버전 |
|---|---|
| Java / Kotlin | 21 LTS / 2.5.0 |
| Spring Boot | 4.2.1 |
| Gradle (Kotlin DSL) | 9.9.4 |
| springdoc-openapi | 3.3.1 |
| MySQL / Redis | 8.4.13 / 8.2.13 |
| 스키마 관리 | Flyway 12.11.0 |
| 테스트 | JUnit 6 (Jupiter), Testcontainers 2.0.5, ArchUnit 1.5.1 |
| 린트 | ktlint 2.0.0 |

Spring Boot 4.2 는 JUnit 6 을 관리한다. 테스트는 JUnit 5 와 같은 `org.junit.jupiter` API 로 작성한다.

## 실행

Docker 가 필요하다.

1. 환경변수 파일을 만든다.

   ```bash
   cp .env.example .env
   ```

2. `.env` 의 비밀번호를 바꾼다. 네이버 로그인을 쓰려면 `NAVER_CLIENT_ID` 와 `NAVER_CLIENT_SECRET` 도 바꾼다.
3. JWT 서명 키를 만든다. 스크립트가 `.env` 의 빈 값을 채운다.

   ```bash
   infrastructure/scripts/generate-jwt-keys.sh
   ```

4. 전체 환경을 실행한다.

   ```bash
   docker compose up -d --build
   ```

5. 상태를 확인한다. 네 컨테이너가 모두 `healthy` 여야 한다.

   ```bash
   docker compose ps
   ```

| | member-service | planning-service |
|---|---|---|
| Health API | http://localhost:8081/api/v1/health | http://localhost:8082/api/v1/health |
| Actuator | http://localhost:8081/actuator/health | http://localhost:8082/actuator/health |
| Swagger UI | http://localhost:8081/swagger-ui.html | http://localhost:8082/swagger-ui.html |

`/api/v1/health` 는 프로세스 응답만 확인한다. `/actuator/health` 는 DB 연결까지 확인한다.

### 문제 해결

- **`address already in use`**: 다른 프로그램이 포트를 쓰고 있다. `.env` 의 `MYSQL_PORT`, `REDIS_PORT` 등을 바꾼다. 컨테이너 간 통신에는 영향이 없다.
- **DB 계정이나 비밀번호를 바꿨는데 접속이 안 된다**: MySQL 초기화 스크립트는 볼륨이 비어 있을 때만 실행된다. `docker compose down -v` 로 볼륨을 지우고 다시 실행한다. 이 명령은 로컬 DB 데이터를 모두 삭제한다.

- **`.env 에 설정해야 합니다`, `generate-jwt-keys.sh 를 실행해야 합니다`**: 이전에 만든 `.env` 에 새 환경변수가 없다. `.env.example` 에서 빠진 항목을 복사하고 실행 순서 3번을 다시 한다.

### 프론트엔드 실행

Node.js 24.5 이상이 필요하다. 전체 환경을 실행한 뒤 진행한다.

```bash
cd frontend
npm ci
npm run dev
```

브라우저에서 http://localhost:3000 을 연다. 백엔드는 `LOGIN_REDIRECT_URI` 의 Origin 만 허용하므로 포트 3000 을 바꾸지 않는다. API 주소를 바꾸려면 `.env.example` 을 `.env.local` 로 복사해 고친다.

화면을 고치기 전에 [`frontend/DESIGN.md`](frontend/DESIGN.md) 의 색, 글꼴, 간격 규칙을 확인한다. 제품 사실은 [`frontend/PRODUCT.md`](frontend/PRODUCT.md) 에 있다.

### 서비스 하나만 로컬에서 실행

```bash
docker compose up -d mysql
set -a; source .env; set +a
cd services/member-service
SPRING_PROFILES_ACTIVE=local ./gradlew bootRun
```

## 빌드와 테스트

서비스마다 독립된 Gradle 프로젝트다. 테스트는 MySQL 컨테이너를 띄우므로 Docker 가 켜져 있어야 한다.

```bash
cd services/member-service   # 또는 services/planning-service
./gradlew build
```

`build` 는 ktlint 검사도 실행한다. 형식 오류는 `./gradlew ktlintFormat` 으로 고친다.

### CI

GitHub Actions 가 `main`, `dev` 로 향하는 PR 과 두 브랜치의 푸시를 검사한다.

| 검사 | 내용 |
|---|---|
| `build` | 서비스별 컴파일, ktlint, ArchUnit, 통합 테스트 |
| `compose` | `.env.example` 과 새로 만든 JWT 키로 전체 환경을 띄우고 Health API 호출, 두 서비스 이미지의 취약점 검사(Trivy) |
| `web` | 프론트엔드의 의존성 취약점 검사(`npm audit`), 린트, 테스트, 빌드 |
| `ieum-check` | 두 서비스의 공통 코드 동기화, 마이그레이션, 서비스 경계 |
| `ci-result` | 위 검사가 모두 성공했는지 확인 |

취약점 검사는 심각도가 HIGH 이상이면 실패한다. 이미지 검사는 수정 버전이 있는 취약점만 센다. 실패하면 해당 의존성이나 베이스 이미지의 버전을 올린다.

새로 공개된 취약점을 찾기 위해 매주 월요일에도 전체 검사를 실행한다. 정기 실행은 `main` 의 코드만 검사한다.

## 구조

```
ieum/
├── .github/                            # CI, Dependabot, PR·이슈 템플릿
├── frontend/                           # React 화면: 로그인, 내 정보, 모임, 초대, 약속과 일정 투표
├── services/
│   ├── member-service/
│   └── planning-service/
├── infrastructure/
│   ├── docker/mysql/init/              # 서비스별 DB 와 계정 생성
│   └── scripts/                        # JWT 키 생성
├── .claude/                            # IEUM 리뷰·점검 스킬과 에이전트
├── docs/                               # 계획 문서, adr/
├── docker-compose.yml
└── .env.example
```

서비스 내부는 헥사고날 아키텍처를 따른다.

```
com.ieum.<service>
├── domain/                  # 도메인 모델, 도메인 서비스, 비즈니스 예외
├── application/
│   ├── port/input/          # 유스케이스 인터페이스
│   ├── port/output/         # 저장소, 외부 시스템 인터페이스
│   └── service/             # 유스케이스 구현, 트랜잭션 경계
├── adapter/
│   ├── input/web/           # Controller, 요청·응답 DTO, 예외 변환
│   └── output/
│       ├── persistence/     # JPA Entity, Repository 구현
│       └── external/        # 다른 서비스와 외부 API 호출
└── config/
```

의존 방향은 `adapter → application → domain` 이다. `ArchitectureTest` 가 빌드할 때마다 검사한다.

## 설계 규칙

- Domain 은 Spring 과 JPA 에 의존해서는 안 된다. JPA Entity 는 `adapter/output/persistence` 에 두고 도메인 모델과 매핑해야 한다.
- 서비스는 다른 서비스의 Entity, Repository, 데이터베이스를 직접 사용해서는 안 된다. DB 계정 권한도 서비스별로 분리돼 있다.
- 다른 서비스의 데이터는 ID 로만 참조하고, `port/output` 뒤의 HTTP 어댑터로 조회해야 한다. 메시징을 도입할 때는 같은 포트에 새 어댑터를 추가할 수 있다.
- 비즈니스 API 와 모든 오류 응답은 `ApiResponse` 형식을 써야 한다. Health API 와 허용하지 않은 Origin 의 CORS 거부(403, 평문)는 예외다.
- 공통 모듈은 두지 않는다. 응답과 예외 클래스의 중복은 서비스의 독립 배포를 위해 허용한다.

```json
{ "success": false, "data": null, "error": { "code": "NOT_FOUND", "message": "요청한 경로를 찾을 수 없습니다." } }
```

## 로그인

| API | 설명 |
|---|---|
| `GET /api/auth/oauth2/naver` | 네이버 인증 페이지로 이동한다 |
| `GET /api/auth/oauth2/naver/callback` | 네이버가 호출한다. 로그인을 처리하고 프론트엔드로 이동한다 |
| `POST /api/auth/refresh` | Access Token 을 응답 본문으로 준다. Refresh Token 쿠키도 새 값으로 바꾼다 |
| `POST /api/auth/logout` | 이 로그인의 Refresh Token 을 폐기한다 |

프론트엔드는 다음 순서로 연동한다.

1. 로그인 버튼을 누르면 브라우저를 `/api/auth/oauth2/naver` 로 이동시킨다. `fetch` 로 호출하지 않는다.
2. 로그인이 끝나면 브라우저가 `LOGIN_REDIRECT_URI` 로 돌아온다. 실패하면 `?error=` 에 `cancelled`, `invalid_state`, `login_failed` 중 하나가 붙는다.
   돌아오는 주소는 하나뿐이다. 보던 화면으로 되돌리려면 떠나기 전에 경로를 저장한다(`frontend/src/returnPath.ts`).
3. `POST /api/auth/refresh` 를 `credentials: "include"` 로 호출해 `accessToken` 을 받는다.
4. API 를 호출할 때 `Authorization: Bearer <accessToken>` 헤더를 보낸다. Access Token 은 메모리에만 둔다.
5. 401 을 받거나 15분이 지나면 3번을 다시 한다.

- 재발급 요청은 반드시 한 번에 하나만 보내야 한다. 여러 탭도 포함한다. 같은 Refresh Token 이 두 번 오면 탈취로 보고 로그인을 해제한다.
- 프론트엔드와 API 는 같은 사이트여야 한다. 예: `ieum.com` 과 `api.ieum.com`. 다른 사이트면 브라우저가 쿠키를 보내지 않는다.
- 다시 로그인해도 이음의 닉네임과 프로필 이미지는 네이버 값으로 바뀌지 않는다.

설계 이유는 [ADR 0007](docs/adr/0007-naver-login-and-jwt.md) 에 있다.

### planning-service 의 인증

planning-service 는 같은 Access Token 을 `JWT_PUBLIC_KEY` 로 직접 검증한다. Health, Actuator, Swagger 를 뺀 모든 경로가 Access Token 을 요구한다. 토큰이 없거나 틀리면 401 을 반환한다.

- planning-service 에 `JWT_PRIVATE_KEY` 를 절대 전달해서는 안 된다.
- `.env` 의 JWT 키를 바꾸면 `docker compose up -d` 로 두 서비스의 컨테이너를 함께 다시 만들어야 한다. `docker compose restart` 는 바뀐 `.env` 를 반영하지 않는다.

설계 이유는 [ADR 0009](docs/adr/0009-planning-access-token-verification.md) 에 있다.

### 네이버 애플리케이션 설정

1. [네이버 개발자센터](https://developers.naver.com/apps) 에서 애플리케이션을 등록하고 네이버 로그인을 추가한다.
2. 제공 정보에서 별명과 프로필 사진을 선택한다. 이메일은 쓰지 않는다.
3. Callback URL 에 `.env` 의 `NAVER_REDIRECT_URI` 와 같은 값을 등록한다.
4. Client ID 와 Client Secret 을 `.env` 에 넣는다. 이 값은 절대 커밋해서는 안 된다.
5. member-service 를 다시 시작하고 브라우저에서 http://localhost:8081/api/auth/oauth2/naver 를 연다.

## 회원 API

| API | 설명 | 인증 | 제공 프로필 |
|---|---|---|---|
| `GET /api/members/{memberId}` | 회원을 조회한다 | 없음 | 전체 |
| `PATCH /api/members/me` | 닉네임을 바꾼다 | Access Token | 전체 |
| `DELETE /api/members/me` | 탈퇴하고 모든 기기의 Refresh Token 을 폐기한다 | Access Token | 전체 |
| `POST /api/members` | OAuth 계정을 확인하지 않고 회원을 만든다 | 없음 | `local`, `test` |

```bash
curl -X PATCH http://localhost:8081/api/members/me -H 'Content-Type: application/json' \
  -H "Authorization: Bearer $ACCESS_TOKEN" -d '{"nickname":"새이름"}'
```

- 닉네임은 2~20자이고 중복을 허용한다. 제어 문자와 보이지 않는 문자는 쓸 수 없다.
- 탈퇴하면 회원 ID 는 남기고 닉네임과 프로필 이미지를 비식별화한다. OAuth 연결은 삭제한다.
- 탈퇴한 뒤 같은 OAuth 계정으로 가입하면 새 회원 ID 를 받는다. 이전 기록과 이어지지 않는다. 이유는 [ADR 0006](docs/adr/0006-member-withdrawal-policy.md) 에 있다.

## 모임 API

planning-service(8082)가 제공한다. 모두 Access Token 이 필요하다.

| API | 설명 | 권한 |
|---|---|---|
| `POST /api/gatherings` | 모임을 만든다. 만든 회원이 모임장이다 | 회원 |
| `GET /api/gatherings` | 참여한 모임을 최신순으로 조회한다 | 회원 |
| `GET /api/gatherings/{gatheringId}` | 참여자와 초대 코드를 포함해 조회한다 | 참여자 |
| `PATCH /api/gatherings/{gatheringId}` | 이름과 설명을 바꾼다 | 모임장 |
| `DELETE /api/gatherings/{gatheringId}` | 모임을 삭제한다. 되돌릴 수 없다 | 모임장 |
| `POST /api/gatherings/{gatheringId}/invite-code` | 초대 코드를 재발급한다 | 모임장 |
| `DELETE /api/gatherings/{gatheringId}/participants/me` | 모임에서 나간다. 모임장은 409 다 | 참여자 |
| `DELETE /api/gatherings/{gatheringId}/participants/{memberId}` | 참여자를 내보내고 초대 코드를 재발급한다 | 모임장 |
| `GET /api/gathering-invites/{code}` | 참여하기 전에 이름과 인원을 확인한다. 모임 ID 는 참여자에게만 준다 | 회원 |
| `POST /api/gathering-invites/{code}/join` | 모임에 참여한다. 이미 참여했으면 현재 상태를 반환한다 | 회원 |

- 이름은 2~30자, 설명은 500자 이하다. 정원은 모임장을 포함해 30명이다.
- `PATCH` 는 빠졌거나 `null` 인 값을 바꾸지 않는다. 설명을 지우려면 빈 문자열을 보낸다.
- 참여하지 않은 모임은 없는 모임과 똑같이 404 다. 참여자에게 권한이 없으면 403 이다.
- 참여자는 회원 ID 만 반환한다. 닉네임은 `GET /api/members/{memberId}` 로 조회한다.

설계 이유는 [ADR 0010](docs/adr/0010-gathering-participation-and-access.md) 에 있다.

## 약속 API

planning-service(8082)가 제공한다. 모두 Access Token 이 필요하다. 한 모임에 약속을 여러 개 만들고, 일정은 약속마다 따로 정한다. 경로는 `/api/gatherings/{gatheringId}/meetups` 로 시작한다.

| API | 설명 | 권한 |
|---|---|---|
| `GET` | 약속 목록을 최신순으로 조회한다. 확정된 날짜와 시간, 일정 후보 수, 확정된 장소 이름을 함께 준다 | 참여자 |
| `POST` | 약속을 만든다. 본문은 `{"name":"1월 산행"}` 이다 | 참여자 |
| `PATCH /{meetupId}` | 이름을 바꾼다. 본문은 `{"name":"2월 산행"}` 이다 | 만든 사람, 모임장 |
| `DELETE /{meetupId}` | 약속과 후보, 표를 삭제한다. 되돌릴 수 없다 | 만든 사람, 모임장 |

- 이름은 2~30자다. 약속은 모임당 100개까지다.
- 일정이나 장소가 확정된 약속을 삭제하면 409 다. 모임장이 먼저 확정을 취소해야 한다.
- 만든 사람이 모임을 나가도 약속은 남는다. 그 뒤에는 모임장만 바꾸거나 삭제한다.

## 일정 API

planning-service(8082)가 제공한다. 모두 Access Token 이 필요하다. 경로는 `/api/gatherings/{gatheringId}/meetups/{meetupId}/schedule` 로 시작한다.

| API | 설명 | 권한 |
|---|---|---|
| `GET` | 후보, 투표한 회원 ID, 확정된 후보 ID 를 날짜순으로 조회한다 | 참여자 |
| `POST /candidates` | 후보를 올린다. 본문은 `{"date":"2027-01-16","startTime":"19:00"}` 이다 | 참여자 |
| `DELETE /candidates/{candidateId}` | 후보와 그 표를 삭제한다 | 올린 사람, 모임장 |
| `PUT /candidates/{candidateId}/votes/me` | 투표한다. 되는 후보마다 호출한다 | 참여자 |
| `DELETE /candidates/{candidateId}/votes/me` | 투표를 취소한다 | 참여자 |
| `PUT /confirmation` | 일정을 확정한다. 본문은 `{"candidateId":1}` 이다 | 모임장 |
| `DELETE /confirmation` | 확정을 취소한다 | 모임장 |

- 바꾸는 요청은 모두 바뀐 일정 전체를 반환한다.
- 날짜와 시간은 한국 시간이다. 날짜는 오늘부터 1년 안이어야 하고, `startTime` 은 비워도 된다.
- 후보는 약속당 20개까지다. 날짜와 시간이 모두 같은 후보는 409 다.
- 지난 날짜의 후보를 확정하면 409 다.
- 확정한 뒤 후보나 투표를 바꾸면 409 다. 확정을 취소하면 다시 바꿀 수 있다.
- 모임을 나가거나 내보낸 회원의 표는 모든 약속에서 지워진다. 그 회원이 올린 후보는 남는다.

설계 이유는 [ADR 0011](docs/adr/0011-schedule-vote-and-confirmation.md) 에 있다.

## 장소 API

planning-service(8082)가 제공한다. 모두 Access Token 이 필요하다. 경로는 `/api/gatherings/{gatheringId}/meetups/{meetupId}/places` 로 시작한다.

| API | 설명 | 권한 |
|---|---|---|
| `GET` | 장소 후보, 투표한 회원 ID, 확정된 후보 ID 를 올린 순서로 조회한다 | 참여자 |
| `POST /candidates` | 장소를 올린다. 본문은 `{"name":"대림창고","mapUrl":"https://naver.me/abc123","memo":"2층"}` 이다 | 참여자 |
| `DELETE /candidates/{candidateId}` | 후보와 그 표를 삭제한다 | 올린 사람, 모임장 |
| `PUT /candidates/{candidateId}/votes/me` | 투표한다. 가고 싶은 곳마다 호출한다 | 참여자 |
| `DELETE /candidates/{candidateId}/votes/me` | 투표를 취소한다 | 참여자 |
| `PUT /confirmation` | 장소를 확정한다. 본문은 `{"candidateId":1}` 이다 | 모임장 |
| `DELETE /confirmation` | 확정을 취소한다 | 모임장 |

- 바꾸는 요청은 모두 바뀐 장소 투표 전체를 반환한다.
- 이름은 1~50자다. `mapUrl` 과 `memo`(100자 이하)는 비워도 된다.
- `mapUrl` 은 네이버 지도의 `https` 주소만 받는다. 호스트는 `naver.me`, `map.naver.com`, `m.map.naver.com`, `m.place.naver.com` 이다.
- 후보는 약속당 20개까지다. 링크가 같거나, 둘 다 링크 없이 이름이 같으면 409 다.
- 장소는 일정과 따로 확정한다. 확정한 뒤 후보나 투표를 바꾸면 409 다.
- 모임을 나가거나 내보낸 회원의 표는 모든 약속에서 지워진다. 그 회원이 올린 장소는 남는다.

설계 이유는 [ADR 0012](docs/adr/0012-place-vote-with-map-link.md) 에 있다.

## 데이터베이스 마이그레이션

서비스는 기동할 때 `src/main/resources/db/migration` 의 SQL 을 Flyway 로 자기 DB 에 적용한다. JPA 는 Entity 와 스키마가 같은지만 검사하고, 다르면 기동이 실패한다.

- 파일 이름은 `V<번호>__<설명>.sql` 이어야 한다. 예: `V1__create_member.sql`
- 번호는 서비스마다 1부터 시작해 1씩 늘려야 한다.
- 머지된 파일은 절대 수정하거나 삭제해서는 안 된다. 고칠 내용은 새 번호의 파일로 추가해야 한다.
- 다른 서비스의 DB 를 참조하는 SQL 은 절대 작성해서는 안 된다.
- Entity 를 추가하거나 바꾸는 PR 은 마이그레이션을 함께 포함해야 한다.

## 결정 기록

구조와 정책의 이유는 [`docs/adr/`](docs/adr/README.md) 에 있다. ADR 이 필요한 변경인지는 같은 문서의 "언제 쓰는가"로 판정한다.

## Claude Code 스킬

| 명령 | 하는 일 |
|---|---|
| `/ieum-check` | 공통 코드 동기화, 마이그레이션, 서비스 경계를 점검한다 |
| `/ieum-review` | 현재 브랜치나 PR 을 리뷰해 `docs/review-*.md` 를 만든다. `gh`, `jq`, `python3` 가 필요하다 |

스킬과 스크립트는 저장소의 코드를 실행한다. 신뢰하지 않는 PR 브랜치를 체크아웃한 상태에서 실행해서는 안 된다.

## 다음 단계

- 서비스 간 인증 방식
- 만료된 Refresh Token 정리, 로그인 API 요청 제한
- 모임장 위임, 회원 탈퇴를 모임에 반영
- 장소 투표 화면
- 코스 도메인과 AI 추천
- 운영 프로필: Swagger UI 비활성화, 로그 형식
