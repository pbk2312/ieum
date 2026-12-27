# IEUM (이음)

[![CI](https://github.com/pbk2312/ieum/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/pbk2312/ieum/actions/workflows/ci.yml)

> 사람과 장소를 잇다.

여러 사람이 모임을 만들고, 장소를 공유하고, 투표로 방문할 장소와 일정을 정하는 서비스의 백엔드다.
현재는 회원 생성·조회·닉네임 변경·탈퇴까지 있다. 로그인과 모임 기능은 아직 없다.

## 서비스

| 서비스 | 책임 | 포트 | 데이터베이스 |
|---|---|---|---|
| member-service | 회원, 인증, 사용자 정보 | 8081 | `ieum_member` |
| planning-service | 모임과 참여자, 장소, 코스, 일정, 투표 | 8082 | `ieum_planning` |

## 기술 스택

| 항목 | 버전 |
|---|---|
| Java / Kotlin | 21 LTS / 2.3.21 |
| Spring Boot | 4.1.4 |
| Gradle (Kotlin DSL) | 8.14.5 |
| springdoc-openapi | 3.1.1 |
| MySQL / Redis | 8.4.13 / 8.2.13 |
| 스키마 관리 | Flyway 12.4.0 |
| 테스트 | JUnit 6 (Jupiter), Testcontainers 2.0.5, ArchUnit 1.5.1 |
| 린트 | ktlint 2.0.0 |

Spring Boot 4.1 은 JUnit 6 을 관리한다. 테스트는 JUnit 5 와 같은 `org.junit.jupiter` API 로 작성한다.

## 실행

Docker 가 필요하다.

1. 환경변수 파일을 만든다.

   ```bash
   cp .env.example .env
   ```

2. `.env` 의 비밀번호를 바꾼다.
3. 전체 환경을 실행한다.

   ```bash
   docker compose up -d --build
   ```

4. 상태를 확인한다. 네 컨테이너가 모두 `healthy` 여야 한다.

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
| `compose` | `.env.example` 로 전체 환경을 띄우고 Health API 호출 |
| `ci-result` | 위 검사가 모두 성공했는지 확인 |

## 구조

```
ieum/
├── .github/                            # CI, Dependabot, PR·이슈 템플릿
├── services/
│   ├── member-service/
│   └── planning-service/
├── infrastructure/docker/mysql/init/   # 서비스별 DB 와 계정 생성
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
- 비즈니스 API 와 모든 오류 응답은 `ApiResponse` 형식을 써야 한다. Health API 는 예외다.
- 공통 모듈은 두지 않는다. 응답과 예외 클래스의 중복은 서비스의 독립 배포를 위해 허용한다.

```json
{ "success": false, "data": null, "error": { "code": "NOT_FOUND", "message": "요청한 경로를 찾을 수 없습니다." } }
```

## 회원 API

| API | 설명 | 제공 프로필 |
|---|---|---|
| `POST /api/members` | 회원과 OAuth 계정을 함께 생성한다 | `local`, `test` |
| `GET /api/members/{memberId}` | 회원을 조회한다 | 전체 |
| `PATCH /api/members/me` | 닉네임을 바꾼다 | `local`, `test` |
| `DELETE /api/members/me` | 탈퇴한다 | `local`, `test` |

`/me` API 는 `X-Temporary-Member-Id` 헤더로 회원을 식별한다. **이 헤더는 인증이 아니다.** 이유는 [ADR 0005](docs/adr/0005-temporary-member-identification.md) 에 있다.

```bash
curl -X POST http://localhost:8081/api/members -H 'Content-Type: application/json' \
  -d '{"nickname":"이음","provider":"NAVER","providerUserId":"sample-1"}'
curl -X PATCH http://localhost:8081/api/members/me -H 'Content-Type: application/json' \
  -H 'X-Temporary-Member-Id: 1' -d '{"nickname":"새이름"}'
```

- 닉네임은 2~20자이고 중복을 허용한다. 제어 문자와 보이지 않는 문자는 쓸 수 없다.
- 탈퇴하면 회원 ID 는 남기고 닉네임과 프로필 이미지를 비식별화한다. OAuth 연결은 삭제한다.
- 탈퇴한 뒤 같은 OAuth 계정으로 가입하면 새 회원 ID 를 받는다. 이전 기록과 이어지지 않는다. 이유는 [ADR 0006](docs/adr/0006-member-withdrawal-policy.md) 에 있다.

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

- 네이버 로그인과 JWT 인증, 서비스 간 인증 방식
- 모임, 장소, 코스, 일정, 투표 도메인 구현
- 운영 프로필: Swagger UI 비활성화, 로그 형식
