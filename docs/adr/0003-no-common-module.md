# 0003. 공통 모듈을 두지 않고 중복 허용

- 상태: 채택
- 날짜: 2026-12-27

## 배경

두 서비스는 같은 응답 형식과 예외 처리를 쓴다. 공통 모듈을 두면 서비스가 함께 빌드되고 함께 배포돼야 한다.

## 결정

공통 모듈을 두지 않는다. 응답, 예외, 테스트 설정은 서비스마다 둔다.

## 대안

공통 모듈: 서비스의 독립 배포를 해치므로 택하지 않았다.

## 결과

- 공통 코드를 고치면 두 서비스를 모두 고쳐야 한다. 컴파일러는 누락을 알려 주지 않는다.
- `.claude/skills/ieum-check/check.sh` 가 두 벌의 차이를 검사한다.

## 코드 위치

- `services/*/src/main/kotlin/com/ieum/*/adapter/input/web/common/**`
- `services/*/src/main/kotlin/com/ieum/*/adapter/input/web/auth/AuthExceptionHandler.kt`
- `services/*/src/main/kotlin/com/ieum/*/domain/exception/**`
