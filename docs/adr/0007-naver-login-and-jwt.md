# 0007. 네이버 로그인과 자체 JWT 인증

- 상태: 채택
- 날짜: 2026-12-27

[0005](0005-temporary-member-identification.md) 를 대체한다.

## 배경

`/api/members/me` 는 인증이 아닌 임시 헤더로 회원을 식별했다. 실제 사용자를 확인할 수단과, 확인한 뒤 요청마다 회원을 식별할 수단이 필요하다. 네이버 토큰은 이음의 회원 ID 와 만료 정책을 담지 못하므로 이음 API 의 인증에 쓸 수 없다.

## 결정

### 로그인
- 네이버 인가 코드 흐름을 `OAuthClient` 포트 뒤의 어댑터로 구현한다. 네이버의 응답 구조는 어댑터 밖으로 나가서는 안 된다.
- state 는 256비트 난수이고 5분짜리 HttpOnly 쿠키에 둔다. 콜백은 쿠키와 파라미터를 비교한다.
- 네이버를 호출하는 동안 DB 트랜잭션을 열어서는 안 된다.
- 네이버의 닉네임과 이미지는 가입할 때만 쓴다. 규칙에 맞지 않으면 닉네임을 만들고 이미지는 비운다.
- 네이버 토큰은 저장하지 않는다. 토큰, 인가 코드, Client Secret 은 절대 로그나 URL 에 남겨서는 안 된다. 네이버가 콜백 URL 로 보내는 인가 코드는 예외다.

### 토큰
- Access Token 은 15분짜리 RS256 JWT 이고 `sub` 는 회원 ID 다. 서명, 만료, 발급자를 검증한다.
- Refresh Token 은 14일짜리 256비트 난수다. DB 에는 SHA-256 해시만 저장한다.
- 재발급할 때마다 Refresh Token 을 바꾼다. 사용한 토큰이 다시 오면 같은 로그인에서 나온 토큰을 모두 폐기한다.
- 로그아웃은 그 로그인의 토큰을, 탈퇴는 회원의 모든 토큰을 폐기한다.
- Refresh Token 은 `HttpOnly`, `Secure`, `SameSite=Strict` 쿠키로, Access Token 은 재발급 응답 본문으로만 전달한다.
- 쿠키를 쓰는 API 는 `SameSite` 와 CORS 의 Origin 검사로 CSRF 를 막는다. 허용하는 Origin 은 `LOGIN_REDIRECT_URI` 의 Origin 하나다.

### API 공개 범위
- `/api/members/me` 는 Access Token 을 요구하고 모든 프로필에 등록한다.
- `GET /api/members/{memberId}` 는 인증 없이 공개한다. 서비스 간 인증 방식을 정할 때 다시 결정한다.
- `POST /api/members` 는 OAuth 계정을 확인하지 않으므로 `local`, `test` 프로필에서만 등록한다. 다른 프로필에서 절대 등록해서는 안 된다.

## 대안

- Spring Security `oauth2Login()`: 로그인 흐름과 세션을 프레임워크가 맡아 유스케이스가 포트를 거치지 않게 되므로 택하지 않았다.
- Access Token 도 쿠키로 전달: 모든 변경 API 에 CSRF 방어가 필요해져 택하지 않았다.
- 일회용 코드로 토큰 교환: 프론트엔드와 API 의 사이트가 다를 때 필요하다. 지금은 저장소와 API 가 하나 더 필요해 택하지 않았다.

## 결과

- 프론트엔드와 API 가 같은 사이트에 있어야 한다. 사이트를 나누거나 모바일 앱을 추가하면 토큰 전달 방식을 다시 정해야 한다.
- 프론트엔드는 재발급을 한 번에 하나만 보내야 한다. 동시에 보내면 로그인이 해제된다.
- 로그아웃하거나 탈퇴해도 이미 발급한 Access Token 은 최대 15분과 허용 시차 1분 동안 유효하다. 탈퇴한 회원의 변경은 도메인이 409 로 거부한다.
- 로그인의 최대 수명은 없다. 재발급할 때마다 만료가 14일 연장된다. 탈취한 토큰은 원래 사용자가 다시 재발급하기 전까지 재사용 감지에 걸리지 않는다.
- 만료된 Refresh Token 은 DB 에 남는다. 정리 작업이 필요하다.
- 서명 키를 바꾸면 기존 Access Token 은 모두 무효가 된다. 사용자는 재발급으로 이어서 쓸 수 있다.
- 회원 ID 를 차례로 넣으면 모든 회원의 닉네임과 이미지를 볼 수 있다.

## 코드 위치

- `services/member-service/src/main/kotlin/com/ieum/member/config/SecurityConfig.kt`
- `services/member-service/src/main/kotlin/com/ieum/member/domain/auth/**`
- `services/member-service/src/main/kotlin/com/ieum/member/application/service/OAuthLoginService.kt`
- `services/member-service/src/main/kotlin/com/ieum/member/application/service/AuthTokenService.kt`
- `services/member-service/src/main/kotlin/com/ieum/member/adapter/input/web/auth/**`
- `services/member-service/src/main/kotlin/com/ieum/member/adapter/input/web/member/TemporaryMemberController.kt`
- `services/member-service/src/main/kotlin/com/ieum/member/adapter/output/external/naver/**`
- `services/member-service/src/main/kotlin/com/ieum/member/adapter/output/token/**`
- `services/member-service/src/main/kotlin/com/ieum/member/adapter/output/persistence/auth/**`
- `services/member-service/src/main/resources/db/migration/V2__create_refresh_token.sql`
- `infrastructure/scripts/generate-jwt-keys.sh`
