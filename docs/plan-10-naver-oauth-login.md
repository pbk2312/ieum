# 네이버 OAuth 2.0 로그인과 이음 JWT 발급

## Context

`member-service` 에는 회원 도메인만 있고 로그인이 없다. `/api/members/me` 는 인증이 아닌 `X-Temporary-Member-Id` 헤더를 쓴다. 네이버 인증으로 회원을 식별하고 이음 자체 JWT 를 발급해, 실제로 로그인할 수 있게 한다.

### 사용자가 정한 것
- **JWT**: 저장소에 구현이 없으므로 이번에 함께 만든다. 커밋은 JWT 와 OAuth 로 나눈다.
- **토큰 전달**: Refresh Token 은 HttpOnly 쿠키, Access Token 은 `/api/auth/refresh` 응답 본문으로 준다. 프론트엔드와 API 는 같은 사이트여야 한다.
- **닉네임**: 네이버 닉네임이 없거나 규칙에 맞지 않으면 자동 생성해 가입시킨다.
- **회원 조회**: `GET /api/members/{id}` 는 공개를 유지한다.

### 요청서와 저장소가 어긋나는 부분

| 발견 | 처리 |
|---|---|
| JWT, `TokenProvider`, Spring Security 가 모든 브랜치에 없다 | 새로 만든다 |
| `ieum-check` 는 두 서비스의 `build.gradle.kts`, `application.yml`, Compose 외 설정이 같아야 통과한다. planning-service 는 건드리지 않아야 한다 | `check.sh` 에 `member-service 전용 시작/끝` 주석 블록을 비교에서 빼는 규칙을 추가한다. 짝이 맞지 않으면 위반이다. 나머지 비교는 유지한다 |
| 공통 `ErrorCode`, `GlobalExceptionHandler` 도 같아야 한다 | 수정하지 않는다. 인증 예외는 `domain/auth` 에 따로 두고, 우선순위가 높은 전용 `AuthExceptionHandler` 가 401 `ApiResponse` 로 바꾼다 |
| ADR 0005: 인증을 도입하는 PR 은 임시 헤더를 반드시 제거하고 ADR 을 대체해야 한다 | `/me` API 를 JWT 로 바꾸고 모든 프로필에 등록한다. `POST /api/members` 는 `local`·`test` 전용으로 남긴다 |
| CI 의 `compose` 는 `.env.example` 만으로 기동한다. 실제 키는 커밋할 수 없다 | 키 생성 스크립트를 만들어 개발자와 CI 가 함께 쓴다 |
| 네이버 공식 문서를 이 환경에서 읽지 못했다 | 실제 API 를 가짜 값으로 호출해 확인한다. 아래 "네이버 API 확인 결과" 참고 |

## 로그인 흐름

```
브라우저 → GET /api/auth/oauth2/naver
  ← 302 네이버 인증 페이지 + oauth_state 쿠키
브라우저 → GET /api/auth/oauth2/naver/callback?code&state
  state 쿠키 대조 → 코드 교환 → 프로필 조회      (트랜잭션 밖, 네이버 호출)
  → 회원 조회 또는 가입                          (트랜잭션 1)
  → Refresh Token 저장                           (트랜잭션 2)
  ← 302 LOGIN_REDIRECT_URI + refresh_token 쿠키, state 쿠키 삭제
프론트 → POST /api/auth/refresh  ← Access Token(본문) + 새 refresh_token 쿠키
```

URL 에는 토큰을 싣지 않는다. 실패하면 같은 고정 주소에 `?error=cancelled | invalid_state | login_failed` 만 붙인다.

## 설계

경로 기준은 `services/member-service/src/main/kotlin/com/ieum/member/` 다.

### Domain: `domain/auth/`
- `RefreshToken`: `memberId`, `familyId`, `tokenHash`, `expiresAt`, `usedAt`, `revokedAt`. 유효 기간 14일과 상태 판정을 담는다.
- `InvalidRefreshTokenException`, `OAuthLoginException(reason)`: `CANCELLED`, `INVALID_STATE`, `FAILED`
- `Member` 에는 닉네임·이미지 규칙을 미리 확인하는 함수만 추가한다. 기존 규칙과 동작은 그대로다.

### Application
- `port/input`: `OAuthLoginUseCase`(시작, 로그인), `RefreshTokenUseCase`, `LogoutUseCase`
- `port/output`
  - `OAuthClient`: 인증 URL 생성, 코드로 `OAuthUserProfile(identity, nickname?, profileImage?)` 조회. 네이버 응답 구조를 모른다.
  - `TokenProvider`: 회원 ID 로 Access Token 발급
  - `RefreshTokenRepository`
- `service/OAuthLoginService`: 트랜잭션을 걸지 않는다. 네이버가 느릴 때 DB 커넥션을 붙잡지 않기 위해서다.
  - 연결된 계정이 있으면 그 회원을 쓰고, 없으면 기존 `RegisterMemberUseCase` 로 가입시킨다.
  - 동시 첫 로그인으로 `DuplicateOAuthAccountException` 이 나면 다시 조회해 로그인시킨다.
  - **기존 회원의 닉네임과 이미지는 갱신하지 않는다.** 이음에서 바꾼 값을 지키기 위해 네이버 값은 가입할 때만 쓴다.
  - 규칙에 맞지 않는 닉네임은 `이음회원-` + 임의 8자, 이미지는 `null` 로 대체한다.
- `service/AuthTokenService`: 발급, 회전, 폐기를 맡는다. OAuth 를 모른다.
- `MemberService.withdraw`: 같은 트랜잭션에서 그 회원의 Refresh Token 을 모두 폐기한다.

### Refresh Token 정책
- 원문은 `SecureRandom` 256비트다. DB 에는 SHA-256 해시만 저장한다. 값 자체가 충분히 길어 bcrypt 는 필요 없다.
- 재발급마다 새 토큰을 만들고 이전 토큰은 사용됨으로 표시한다. 새 토큰의 유효 기간은 다시 14일이다.
- 사용된 토큰이 또 오면 탈취로 보고 같은 `familyId` 를 모두 폐기한다. **401 을 던져도 이 폐기는 커밋돼야 한다.**
- 해시로 조회할 때 행을 잠가 동시 재발급을 직렬화한다. 같은 토큰의 동시 요청은 재사용으로 처리되므로 프론트엔드는 재발급을 한 번에 하나만 보내야 한다. README 에 적는다.
- 탈퇴한 회원은 재발급할 수 없다. 로그아웃은 그 family 를 폐기하고, 토큰이 없거나 틀려도 204 다.

### Output Adapter
- `external/naver/`: `NaverOAuthClient`, `NaverOAuthProperties`, `NaverTokenResponse`, `NaverUserInfo`
  - `RestClient` 에 연결 2초, 읽기 3초 제한을 둔다. Client Secret 은 URL 이 아닌 POST 본문으로 보낸다.
  - HTTP 200 이어도 `error` 필드, 빈 토큰, `resultcode != "00"`, 빈 `id` 는 실패로 본다.
  - 이메일은 읽지 않는다. 네이버 토큰은 프로필 조회 후 버리고, 코드·토큰·응답 본문은 로그에 남기지 않는다.
- `token/`: `JwtTokenProvider`, `JwtProperties`. `sub`=회원 ID, `iss`, `iat`, `exp`(15분), `jti`
- `persistence/auth/`: Entity, Repository, Adapter
- `db/migration/V2__create_refresh_token.sql`: `refresh_tokens`. `token_hash` 유니크, `family_id`·`member_id` 인덱스, `members` FK

직접 만든 JWT 파서 대신 Spring Security 의 Nimbus 인코더·디코더를 쓴다. `oauth2Login()` 은 쓰지 않는다. 세션과 Security 타입이 로그인 흐름을 차지해 요청한 포트 구조와 맞지 않는다.

### Input Adapter 와 Config

| API | 성공 | 실패 |
|---|---|---|
| `GET /api/auth/oauth2/naver` | 302 네이버 | - |
| `GET /api/auth/oauth2/naver/callback` | 302 프론트엔드 | 302 프론트엔드 `?error=` |
| `POST /api/auth/refresh` | 200 `{accessToken, expiresIn}` | 401, 쿠키 삭제 |
| `POST /api/auth/logout` | 204, 쿠키 삭제 | - |
| `PATCH`·`DELETE /api/members/me` | 기존과 같음 | 토큰이 없거나 틀리면 401 |

요청한 경로는 기존 `/api/members` 규칙과 충돌하지 않는다.

- `config/SecurityConfig`: 무상태. Health, Actuator, Swagger, `/api/auth/**`, `GET /api/members/{id}` 와 임시 `POST /api/members` 만 열고 나머지는 인증을 요구한다. 디코더는 서명, 만료, 발급자를 검증한다. 401 은 `HandlerExceptionResolver` 로 넘겨 `ApiResponse` 형식을 지킨다.
- **state**: 256비트 난수를 `HttpOnly`, `SameSite=Lax`, 5분 쿠키에 담고 콜백에서 상수 시간으로 비교한다. 로그인을 시작한 브라우저만 통과하고, 서버 세션이 필요 없다. 콜백은 결과와 관계없이 쿠키를 지운다. 코드의 일회성은 네이버가 보장한다.
- **refresh_token 쿠키**: `HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/auth`. `Secure` 는 `local` 에서만 끈다.
- **쿠키 API 의 CSRF**: `SameSite=Strict` 와, 허용한 프론트엔드 Origin 외에는 거부하는 CORS 로 막는다. Security 의 CSRF 토큰은 끈다.

### 환경변수

| 이름 | 용도 |
|---|---|
| `NAVER_CLIENT_ID`, `NAVER_CLIENT_SECRET`, `NAVER_REDIRECT_URI` | 네이버 애플리케이션. `.env.example` 에는 `changeMe` 형식의 자리표시자만 둔다 |
| `JWT_PRIVATE_KEY`, `JWT_PUBLIC_KEY` | DER(PKCS#8, X.509)을 한 줄 Base64 로 쓴다. PEM 의 줄바꿈은 `.env` 와 Compose 에서 깨진다 |
| `LOGIN_REDIRECT_URI` (추가) | 로그인 후 이동할 고정 주소이자 CORS 허용 Origin. 요청에서 받지 않아 오픈 리다이렉트가 없다 |

값이 없거나 URI 가 잘못됐거나 키가 2048비트 미만이거나 짝이 맞지 않으면 기동을 막는다. `infrastructure/scripts/generate-jwt-keys.sh` 가 비어 있는 키만 `.env` 에 채우고 값은 출력하지 않는다. 테스트 키는 실행할 때 메모리에서 만든다.

### 네이버 API 확인 결과

공식 문서를 읽지 못해 가짜 값으로 실제 API 를 호출해 확인했다. 다르게 동작하면 `external/naver` 안에서만 고친다.

- 확인함: 토큰 API 는 POST 본문을 읽고, 실패해도 HTTP 200 과 `error` 를 보낸다. 프로필 API 는 잘못된 토큰에 HTTP 401 과 `resultcode: 024` 를 보낸다.
- 확인하지 못함: 실제 계정의 성공 응답, 취소할 때 콜백에 오는 값(`error=access_denied` 로 가정), PKCE 지원 여부. PKCE 는 쓰지 않는다.

## 변경 파일

- **신규**: 위 `domain/auth`, 포트, 서비스, Adapter, `AuthController`, `AuthExceptionHandler`, `SecurityConfig`, `V2`, 키 스크립트, `docs/adr/0007-*.md`
- **수정(member)**: `build.gradle.kts`(security, oauth2-resource-server, restclient, security-test), `application.yml`, `application-local.yml`, `Member.kt`, `MemberService.kt`, `MemberController.kt`, `TemporaryMemberController.kt`, 관련 테스트
- **수정(공용)**: `docker-compose.yml` 의 member-service 환경변수, `.env.example`, `ci.yml` 의 키 생성 단계, `check.sh`, `README.md`, ADR 목록과 0005 의 상태
- **변경 없음**: `services/planning-service/**`, `ArchitectureTest`, 공통 응답·예외

## 작업 순서

각 단계는 실패하는 테스트를 먼저 쓴다. 새 Spring API 는 Context7 로 확인한다.

1. 최신 `origin/dev` 에서 `feat/10-naver-oauth-login` 브랜치를 만들고 이 계획을 `docs/plan-10-naver-oauth-login.md` 로 저장한다.
2. `check.sh` 전용 블록 규칙과 의존성
3. JWT 발급·검증, `SecurityConfig`, 키 스크립트, 환경변수, CI
4. `V2`, Refresh Token 저장·회전·폐기, 재발급·로그아웃 API, 탈퇴 연동
5. `/me` 를 JWT 로 전환하고 임시 헤더 제거
6. `NaverOAuthClient` 와 로그인 유스케이스, 시작·콜백 API
7. ADR 0007(0005 대체), README
8. 전체 검증 후 단계별 로컬 커밋. **이슈 생성, 푸시, PR 은 확인받고 한다.**

## 테스트

실제 네트워크는 쓰지 않는다. 네이버 응답은 `MockRestServiceServer`, 전체 흐름은 가짜 `OAuthClient` 로 대신한다.

- **로그인**: 신규 가입, 기존 회원 로그인(닉네임 유지), 동시 첫 로그인 시 회원 한 명, 닉네임·이미지가 없거나 잘못된 경우
- **콜백**: state 불일치·쿠키 없음(네이버를 호출하지 않음), 사용자 취소, 잘못된 코드, 이동 URL 에 토큰이 없음, 쿠키 속성
- **네이버 Adapter**: 정상 변환, 200 + `error`, 4xx·5xx, 시간 초과, 깨진 JSON, 프로필 실패, `id` 없음
- **JWT**: `sub`·`iss`·15분 만료, 다른 키 서명·만료·다른 발급자 거부, 짝이 맞지 않는 키로 기동 실패
- **Refresh**: 재발급, DB 에 원문이 없음, 재사용 시 family 폐기가 401 뒤에도 남음, 동시 재발급, 만료, 로그아웃·탈퇴 후 거부
- **보안**: `/me` 의 401 이 `ApiResponse` 형식, 허용하지 않은 Origin 의 재발급 거부, `local`·`test` 외에서 `POST /api/members` 미등록

## 검증

1. `services/member-service` 에서 `./gradlew clean build`: 테스트, ArchUnit, ktlint
2. `services/planning-service` 에서 `./gradlew build`, `git diff origin/dev -- services/planning-service` 가 비어 있는지 확인
3. `bash .claude/skills/ieum-check/check.sh`. 전용 블록 밖을 임시로 바꾸면 여전히 실패하는지도 확인하고 되돌린다.
4. 별도 Compose 프로젝트 이름과 포트로 기동한다. 실행 중인 컨테이너와 볼륨은 건드리지 않는다. `curl` 로 시작 API 의 302 와 state 쿠키, 잘못된 콜백, `/me` 401 을 확인하고 로그에 시크릿이 없는지 본다.
5. **실제 네이버 로그인은 사용자의 Client ID 와 Secret 이 필요하다.** 개발자센터에 `http://localhost:8081/api/auth/oauth2/naver/callback` 을 등록하고 `.env` 에 값을 직접 넣은 뒤 브라우저로 로그인, 재발급, 로그아웃을 확인한다. 이 확인 전에는 실제 연동이 검증됐다고 보고하지 않는다.
