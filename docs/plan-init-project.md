# IEUM(이음) 백엔드 초기 구축 계획

## Context

여러 사람이 모임을 만들고 장소·일정을 투표로 정하는 서비스 IEUM의 백엔드 기반을 만든다. 이번 단계는 비즈니스 기능 없이 **컴파일·테스트·`docker compose up` 이 실제로 되는 최소 구조**가 목표다. 서비스는 `member-service` 와 `planning-service` 두 개다.

확인한 현재 상태:
- `ieum` 폴더는 없다. `/Users/park/projects/ieum` 에 새로 만든다. 덮어쓸 파일이 없다.
- 홈 폴더(`/Users/park`)가 git 저장소로 잡혀 있다. `ieum` 안에서 `git init` 을 먼저 해야 한다.
- JDK 21.0.6 이 있다. Docker Desktop 은 설치돼 있으나 꺼져 있다. 3306, 6379, 8081, 8082 포트는 비어 있다.

사용자가 정한 것: 로컬 커밋까지만(푸시 없음), 테스트 DB 는 Testcontainers.

## 버전

| 항목 | 버전 | 이유 |
|---|---|---|
| Spring Boot | 4.1.4 | 3.5 는 2026-06-30 에 무상 지원 종료, 4.0 은 2026-12-31 종료 예정. 4.2 는 나온 지 한 달. 4.1 은 2027-07-31 까지 지원 |
| Kotlin | 2.3.21 | Boot 4.1.4 가 관리하는 버전 |
| Gradle | 8.14.5 (wrapper) | Boot 지원 범위(8.14 이상) 안의 보수적 선택. `splearn` 에서 이미 사용 중 |
| springdoc-openapi | 3.1.1 | Boot 4.1.0 기준으로 빌드된 릴리스 |
| dependency-management 플러그인 | 1.1.7 | |
| Hibernate, MySQL 드라이버, JUnit 6(Jupiter), Testcontainers 2.0.5 | Boot BOM 관리 | 직접 지정하지 않음 |
| ArchUnit | 1.5.1 | 계층 의존성 자동 검증(테스트 전용) |
| 이미지 | `mysql:8.4.13`, `redis:8.2.13-alpine`, `eclipse-temurin:21-jdk-noble` / `21-jre-noble` | |

주의: Boot 4.1 의 테스트 엔진은 JUnit 5 가 아니라 **JUnit 6** 이다. `org.junit.jupiter` API 를 그대로 쓰므로 테스트 작성 방식은 같다. JUnit 5 로 고정하려면 지원이 끝난 Boot 3.5 를 써야 해서 택하지 않았다.

## 구조

```
ieum/
├── services/
│   ├── member-service/      # 독립 Gradle 프로젝트: wrapper, build/settings.gradle.kts, Dockerfile, .dockerignore
│   └── planning-service/    # 같은 구성
├── infrastructure/docker/mysql/init/01-create-databases.sh
├── docs/plan-init-project.md
├── docker-compose.yml  .env.example  .gitignore  .editorconfig  README.md
```

루트에는 Gradle 빌드를 두지 않는다. 각 서비스는 단독으로 빌드된다.

서비스 내부 패키지 (`com.ieum.member`, `com.ieum.planning` 동일):

```
domain/
  exception/            BusinessException, ErrorCode (순수 Kotlin)
  <도메인별 패키지>      member: member, auth / planning: gathering, place, course, schedule, vote
application/port/input, port/output, service
adapter/input/web/      HealthController, HealthResponse
adapter/input/web/common/  ApiResponse, GlobalExceptionHandler
adapter/output/persistence, output/external
config/                 OpenApiConfig
```

- 아직 코드가 없는 패키지는 `.gitkeep` 만 둔다. 가짜 Entity·Port·Service 는 만들지 않는다.
- Participant 는 모임에 종속되므로 `gathering` 안에 둔다. 최종 애그리거트 경계는 기능 구현 때 확정한다.
- 의존 방향: `adapter → application → domain`. JPA Entity 는 `adapter/output/persistence` 에만 두고 도메인 모델과 매핑한다.

## 주요 결정

1. **Health 응답은 공통 응답으로 감싸지 않는다.** 요청한 `{"status","service"}` 형태를 그대로 지킨다. `ApiResponse<T>`(`success`, `data`, `error`)는 이후 비즈니스 API 와 모든 오류 응답에 쓴다.
2. **Health 는 UseCase 없이 Controller 만 둔다.** 비즈니스 규칙이 없다. `/api/v1/health` 는 프로세스 생존만, `/actuator/health` 는 DB 까지 확인한다.
3. **오류 처리:** `ErrorCode` 는 HTTP 를 모른다. HTTP 상태 변환은 `GlobalExceptionHandler`(`ResponseEntityExceptionHandler` 상속)가 한다. 예상 못 한 예외는 로그에 남기고 내부 메시지는 응답에 넣지 않는다.
4. **DB 소유권:** MySQL 컨테이너는 하나지만 DB 와 계정을 서비스별로 나눈다. 각 계정은 자기 DB 권한만 갖는다.
5. **공통 코드 중복을 허용한다.** 공통 모듈 금지 조건에 따라 응답·예외 클래스를 서비스마다 둔다.
6. **Redis 는 컨테이너만 띄운다.** 서비스에 Redis 의존성을 넣지 않는다.
7. **ArchUnit 추가:** 요청에 없던 테스트 의존성이다. Domain 의 Spring·JPA 의존과 계층 역참조를 빌드에서 막는다. 빈 패키지가 있으므로 빈 대상은 허용한다.
8. **비동기 메시징 대비:** 지금은 코드를 넣지 않는다. 나중에 `port/output` 의 구현체로 추가할 수 있음을 README 에 적는다.

## 설정

- `application.yml`: 이름, 포트(8081/8082), `${DB_HOST}` 등 환경변수 기반 datasource, `ddl-auto: validate`, `open-in-view: false`, springdoc 경로, Actuator 는 `health,info` 만 노출하고 probes 활성화.
- `application-local.yml`: 호스트·포트의 로컬 기본값과 SQL 로그. 비밀번호는 기본값을 두지 않는다.
- `src/test/resources/application-test.yml`: 환경변수 없이 테스트가 돌도록 datasource 자리표시자를 덮는다. 실제 연결은 `@ServiceConnection` 이 제공한다.
- `docker-compose.yml`: bridge 네트워크 `ieum-network`, 볼륨 `mysql-data`, 네 컨테이너 모두 healthcheck. 두 서비스는 MySQL 이 `service_healthy` 일 때 시작한다. MySQL·Redis 포트는 `127.0.0.1` 에만 연다. 필수 비밀값은 `${VAR:?}` 로 누락을 바로 알린다.
- `Dockerfile`: 멀티 스테이지, 비루트 사용자, 레이어 분리 jar. 이미지 빌드에서는 Docker 가 필요한 테스트를 돌리지 않는다. healthcheck 도구는 JRE 이미지에 있는 것을 확인해 쓴다.
- `.env` 는 git 에서 제외한다. `.env.example` 에는 예시 값만 둔다.

## 실행 순서

1. `ieum` 생성 → `git init -b main` → `git rev-parse --show-toplevel` 이 `ieum` 인지 확인. 다르면 중단.
2. `main` 에 README 초안과 `.gitignore` 로 최초 커밋 1개. `dev` → `chore/init-project` 브랜치 생성. 이 계획을 `docs/plan-init-project.md` 로 저장.
3. `member-service`: Gradle 설정과 wrapper(`splearn/gradle` 의 8.14.5 재사용) → 테스트 먼저 작성 → 설정·Health·오류 처리 구현 → `./gradlew build`.
4. `planning-service`: 같은 패턴으로 구성하고 빌드.
5. Dockerfile, MySQL 초기화 스크립트, Compose, `.env.example`.
6. 아래 검증을 모두 실행하고 README 완성.
7. `chore:`, `feat:`, `docs:` 단위로 로컬 커밋. 푸시하지 않는다.

Boot 4 는 모듈과 패키지가 바뀌었다. `spring-boot-starter-webmvc`, `spring-boot-starter-webmvc-test`, `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest` 를 쓰고, Jackson 3 Kotlin 모듈과 Testcontainers 2 좌표는 구현 시 Context7 로 확인한다.

## 테스트 (서비스별)

- `*ApplicationTests`: MySQL 8.4 컨테이너로 Context 실행
- `HealthControllerTest`: 상태 200 과 JSON 이 정확히 일치
- `GlobalExceptionHandlerTest`: 비즈니스 예외, 잘못된 요청, 없는 경로, 예상 못 한 예외의 응답 형식
- `ApplicationConfigTest`: 서비스 이름, 포트, JPA 설정값
- `ArchitectureTest`: 계층 의존 방향과 Domain 순수성

## 검증

Docker Desktop 을 켠 뒤 실행한다.

1. 각 서비스 폴더에서 `./gradlew clean build` 성공, 테스트 리포트의 실행 건수와 실패 0건 확인
2. `.env.example` 로 로컬 `.env` 를 만들고 `docker compose up -d --build` → `docker compose ps` 에서 네 컨테이너 모두 `healthy`
3. 8081, 8082 각각 `/api/v1/health`, `/actuator/health`, `/swagger-ui.html`, `/v3/api-docs` 호출
4. member 계정으로 `ieum_planning` 접근이 거부되는지, 반대도 확인
5. `docker compose down` 후 다시 올려 MySQL 데이터가 남는지 확인
6. planning-service 만 멈춰도 member-service 가 응답하는지 확인
7. `git status` 와 `git check-ignore .env` 로 비밀값이 커밋되지 않는지 확인

완료 후 요청한 8개 항목(최종 구조, 버전, 책임, 의존 방향, Docker 실행법, 접속 주소, 빌드·테스트 결과, 향후 과제)을 정리한다. 향후 과제에는 Flyway 도입, 인증, 도메인 구현, CI 를 넣는다.
