# 0005. 인증 도입 전 임시 회원 식별

- 상태: 대체됨 (0007)
- 날짜: 2026-12-27

## 배경

회원 기능을 네이버 로그인과 JWT 보다 먼저 만든다. `/api/members/me` 는 요청한 회원을 알아야 하지만 확인할 인증 수단이 없다. 회원 생성 API 는 OAuth 식별자를 요청 본문으로 받으므로, 공개하면 다른 사람의 계정을 선점할 수 있다.

## 결정

- `/api/members/me` 는 `X-Temporary-Member-Id` 헤더의 회원 ID 로 회원을 식별한다. 이 헤더는 인증이 아니다.
- 회원 생성, 닉네임 변경, 탈퇴 API 는 `local`, `test` 프로필에서만 등록한다. 다른 프로필에서 절대 등록해서는 안 된다.
- 회원 ID 의 출처는 웹 어댑터만 안다. 유스케이스는 `memberId` 를 인자로 받는다.
- 인증을 도입하는 PR 은 이 헤더를 반드시 제거하고 이 ADR 을 대체해야 한다.

## 대안

모든 프로필에서 헤더 허용: 인증을 구현하기 전에 배포하면 누구나 다른 회원을 바꿀 수 있어 택하지 않았다.

## 결과

- 인증을 도입하기 전에는 `local`, `test` 가 아닌 환경에서 회원을 만들 수 없다.
- 회원 조회 API 는 모든 프로필에서 인증 없이 열려 있다. 공개 범위는 인증을 도입할 때 다시 정한다.

## 코드 위치

- `services/member-service/src/main/kotlin/com/ieum/member/adapter/input/web/member/TemporaryMemberController.kt`
- `services/member-service/src/test/kotlin/com/ieum/member/adapter/input/web/member/TemporaryMemberApiProfileTest.kt`
