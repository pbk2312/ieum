# planning-service 의 Access Token 검증

## Context

`member-service` 는 네이버 로그인과 JWT 발급까지 끝났다. `planning-service` 에는 Health API 와 공통 코드만 있고 인증이 없다. 다음에 만들 모임, 장소, 코스, 일정, 투표 API 는 모두 요청한 회원을 알아야 한다. 이번 PR 은 `planning-service` 가 이음 Access Token 을 스스로 검증하게 한다. 사용자가 범위를 "JWT 검증만"으로 정했다. 모임 도메인은 다음 PR 이다.

## 결정

- **공개키로 직접 검증한다.** 서명(RS256), 만료, 발급자(`ieum-member-service`)를 확인한다. 요청마다 `member-service` 를 부르지 않으므로 그 서비스가 멈춰도 검증된다.
- **개인키는 절대 넘기지 않는다.** `planning-service` 에는 `JWT_PUBLIC_KEY` 만 전달한다.
- **기본은 인증 필요다.** Health, Actuator, Swagger 만 연다. 이후 추가하는 API 는 따로 설정하지 않아도 보호된다.
- **CORS 는 `LOGIN_REDIRECT_URI` 의 Origin 하나만 허용한다.** `member-service` 와 같은 값을 써서 `.env` 에 새 변수를 만들지 않는다. 쿠키를 쓰지 않으므로 `allowCredentials` 는 켜지 않는다.
- **401 은 `ApiResponse` 형식이다.** `member-service` 처럼 `HandlerExceptionResolver` 로 넘긴다.

## 준비

1. **`services/member-service/build.gradle.kts` 의 커밋하지 않은 수정을 되돌린다.** `전용 시작/끝` 표시를 지운 수정이고, 지금 `check.sh` 가 이것 때문에 실패한다. 다른 미추적 파일은 건드리지 않는다.
2. GitHub 이슈 "planning-service 의 Access Token 검증"을 만든다.
3. 최신 `origin/dev` 에서 `feat/<이슈번호>-planning-jwt` 브랜치를 만든다. 이 계획을 `docs/plan-<이슈번호>-planning-jwt.md` 로 저장한다.

PR #13 이 먼저 머지되면 좋다. 아니어도 진행할 수 있지만 README 와 ADR 목록에서 충돌이 날 수 있다. ADR 번호는 #13 이 0008 을 쓰므로 0009 로 한다.

## 변경 파일

### planning-service (`com/ieum/planning/`)
| 파일 | 내용 |
|---|---|
| `config/SecurityConfig.kt` | 무상태 필터 체인 하나, CORS, `JwtDecoder`, 401 처리. `member-service` 의 `SecurityConfig.kt` 에서 `apiFilterChain` 부분을 따른다. 인코더와 `/api/auth` 체인은 없다 |
| `config/JwtProperties.kt` | `issuer`, `publicKey` 만 받는다. 빈 값, 잘못된 형식, 2048비트 미만이면 기동을 막는다. 오류에 키 값을 넣지 않는다 |
| `config/WebProperties.kt` | `LOGIN_REDIRECT_URI` 에서 Origin 을 얻는다. 검증 규칙은 `AuthWebProperties` 와 같다 |
| `adapter/input/web/auth/AuthExceptionHandler.kt` | `member-service` 의 같은 파일을 옮긴다 |
| `application.yml`, `application-test.yml` | `ieum.auth` 설정과 테스트 값 |

### 두 서비스 공통
- `build.gradle.kts`: resource-server 스타터(본체, 테스트)를 공통 의존성으로 옮긴다. `restclient` 만 `member-service 전용` 으로 남긴다.
- `HealthControllerTest`, `GlobalExceptionHandlerTest`: `addFilters = false` 가 두 서비스에 모두 필요해진다. `// member-service 전용` 표시를 지우고 정식 import 로 바꾼다.

### 저장소
- `.claude/skills/ieum-check/check.sh`, `SKILL.md`: `planning-service 전용 시작/끝` 블록도 비교에서 뺀다. 짝이 맞지 않으면 위반이다. 나머지 비교는 유지한다.
- `docker-compose.yml`: `planning-service` 에 `JWT_PUBLIC_KEY`, `LOGIN_REDIRECT_URI` 를 넘긴다. 포트도 `member-service` 처럼 `127.0.0.1` 에만 연다. 지금은 모든 인터페이스에 열려 있다.
- `docs/adr/0009-planning-access-token-verification.md` 와 ADR 목록. 대안은 JWKS 엔드포인트이고, 키를 자주 바꾸지 않는 지금은 엔드포인트와 캐시가 더 필요해 택하지 않는다. 결과에는 아래 두 가지를 적는다.
  - 키를 바꾸면 두 서비스를 함께 다시 배포해야 한다.
  - 탈퇴한 회원의 토큰도 만료까지 최대 16분 동안 통과한다.
- `README.md`: 인증 설명과 "다음 단계". 서비스 간 인증 방식은 미정으로 남긴다.

## 작업 순서

실패하는 테스트를 먼저 쓴다. Spring Security API 는 Context7 로 확인한다.

1. `check.sh` 규칙 확장
2. 의존성과 공통 테스트 정리
3. `JwtProperties`, `WebProperties`, `SecurityConfig`, `AuthExceptionHandler`
4. Compose, ADR, README
5. 전체 검증. 커밋, 푸시, PR 은 결과를 보여 준 뒤 확인받고 한다.

## 테스트

보호할 API 가 아직 없으므로 없는 경로로 확인한다. 토큰이 유효하면 404, 아니면 401 이다. 가짜 컨트롤러는 만들지 않는다. 키는 `TestJwtKeyConfig` 처럼 실행할 때 메모리에서 만든다.

- 토큰 없음, 깨진 토큰, 다른 키, 만료, 다른 발급자: 401 과 `ApiResponse` 형식
- 유효한 토큰: 404
- Health, Actuator, Swagger: 토큰 없이 200
- 허용한 Origin 의 preflight 는 통과하고 다른 Origin 은 403
- 잘못된 공개키로 기동 실패, 오류에 키 값이 없음

## 검증

1. 두 서비스에서 각각 `./gradlew clean build`
2. `bash .claude/skills/ieum-check/check.sh` 통과. 전용 블록 밖을 임시로 바꾸면 여전히 실패하는지 보고 되돌린다.
3. 별도 Compose 프로젝트 이름과 포트로 기동한다. 실행 중인 컨테이너와 볼륨은 건드리지 않는다.
   - 로컬 개인키로 서명한 시험용 토큰을 8082 쪽에 보내 404 를, 토큰 없이 보내 401 을 확인한다. 키와 토큰은 출력하지 않는다.
   - `planning-service` 컨테이너에 `JWT_PRIVATE_KEY` 가 없는지 이름만 확인한다.
   - `member-service` 를 멈춘 상태에서도 검증되는지 확인한다.

## 범위 밖

모임 도메인과 첫 마이그레이션(다음 PR), 회원 정보 조회용 HTTP 어댑터, 서비스 간 인증, Refresh Token 정리, 로그인 요청 제한, 프론트엔드.
