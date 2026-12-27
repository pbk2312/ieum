# 0006. 탈퇴 회원의 ID 보존과 비식별화

- 상태: 채택
- 날짜: 2026-12-27

## 배경

서비스는 다른 서비스의 데이터를 ID 로만 참조한다([0001](0001-service-split-and-db-ownership.md)). 탈퇴할 때 회원을 지우면 다른 서비스에 남은 회원 ID 를 조회할 수 없다. 지난 모임의 참여자를 표시할 때 이 조회가 필요하다. 반면 개인정보와 로그인 수단은 탈퇴 후에 남길 이유가 없다.

## 결정

- 탈퇴한 회원의 행과 ID 는 절대 삭제해서는 안 된다. 상태를 `WITHDRAWN` 으로 바꾼다.
- 탈퇴할 때 닉네임은 `탈퇴한 회원` 으로 바꾸고 프로필 이미지는 지워야 한다.
- OAuth 연결은 삭제해야 한다. 비식별화와 한 트랜잭션으로 처리한다.
- 탈퇴한 회원을 ID 로 조회하면 404 가 아니라 200 과 비식별화된 정보를 반환한다.
- 같은 OAuth 계정으로 다시 가입하면 새 회원 ID 를 발급한다.
- 탈퇴한 회원의 변경과 재탈퇴는 409 로 거부한다.

## 대안

기록 없음.

## 결과

- 다른 서비스는 탈퇴한 회원의 ID 를 그대로 저장해도 된다. 활성 회원인지는 `status` 로 구분해야 한다.
- 재가입한 회원은 이전 기록과 이어지지 않는다. 탈퇴를 되돌릴 수 없다.

## 코드 위치

- `services/member-service/src/main/kotlin/com/ieum/member/domain/member/Member.kt`
- `services/member-service/src/main/kotlin/com/ieum/member/application/service/MemberService.kt`
