# 0009. planning-service 의 Access Token 직접 검증

- 상태: 채택
- 날짜: 2026-12-28

## 배경

모임, 장소, 투표 API 는 요청한 회원을 알아야 한다. Access Token 은 `member-service` 가 발급한다([0007](0007-naver-login-and-jwt.md)). `planning-service` 가 이 토큰을 믿을 방법이 필요하다.

## 결정

- `planning-service` 는 환경변수로 받은 공개키로 토큰을 직접 검증한다. 서명(RS256), 만료, 발급자를 확인한다.
- 개인키는 `member-service` 만 가진다. `planning-service` 에 절대 전달해서는 안 된다.
- Health, Actuator, Swagger 를 뺀 모든 경로는 인증을 요구한다. 공개할 API 는 `SecurityConfig` 에 명시해야 한다.
- 브라우저 요청은 `LOGIN_REDIRECT_URI` 의 Origin 만 허용한다. 쿠키는 받지 않는다.

## 대안

- `member-service` 의 JWKS 엔드포인트에서 공개키 조회: 키를 바꿀 때 `planning-service` 를 다시 배포하지 않아도 된다. 지금은 키를 자주 바꾸지 않아 엔드포인트와 캐시를 더하지 않는다.

## 결과

- `member-service` 가 멈춰도 이미 발급한 토큰을 검증할 수 있다.
- 키를 바꾸면 두 서비스를 함께 다시 배포해야 한다.
- 로그아웃하거나 탈퇴한 회원의 토큰도 최대 15분과 허용 시차 1분 동안 통과한다. `planning-service` 는 탈퇴 여부를 알 수 없다.
- 서비스가 다른 서비스를 호출할 때의 인증 방식은 아직 정하지 않았다.

## 코드 위치

- `services/planning-service/src/main/kotlin/com/ieum/planning/config/**`
- `services/planning-service/src/main/kotlin/com/ieum/planning/adapter/input/web/auth/**`
- `services/planning-service/src/main/resources/application.yml`
- `docker-compose.yml`
