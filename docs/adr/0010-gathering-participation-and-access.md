# 0010. 모임 참여와 권한, 동시성 제어

- 상태: 채택
- 날짜: 2026-12-29

## 배경

장소, 코스, 일정, 투표는 모두 모임에 속한다. 누가 모임에 들어오고 무엇을 할 수 있는지를 먼저 정해야 한다. 정원과 권한은 여러 요청이 겹쳐도 지켜져야 한다.

## 결정

- 초대 코드를 아는 로그인 회원은 승인 없이 참여한다. 코드는 `SecureRandom` 16바이트로 만든다. 만료는 없고, 모임장이 재발급하면 이전 코드는 바로 무효다.
- 참여자를 내보내면 코드도 반드시 재발급해야 한다. 아니면 내보낸 회원이 바로 돌아온다.
- 모임장은 `gatherings.owner_id` 하나로만 정한다. 참여자 행에 역할을 두지 않는다. 모임장은 나갈 수 없다.
- 참여하지 않은 회원에게는 없는 모임과 똑같은 404 를 반환해야 한다. 참여자에게 권한이 없으면 403 이다.
- 기존 모임을 바꾸는 유스케이스는 모임 행을 ID 로 `SELECT ... FOR UPDATE` 한 뒤 인원과 권한을 확인해야 한다. 이 트랜잭션은 `READ_COMMITTED` 로 실행한다.
- 초대 코드로는 절대 잠가서는 안 된다. 코드로 ID 만 조회하고, 잠근 뒤 코드가 그대로인지 다시 확인한다.

## 대안

- 초대 코드로 바로 잠금: 코드 인덱스를 먼저 잠그므로, 모임 행을 먼저 잠그는 재발급과 교착 상태가 될 수 있어 택하지 않았다.
- `REPEATABLE READ` 유지: 코드로 ID 를 조회할 때 스냅샷이 정해져, 잠근 뒤에도 이전 인원을 센다.

## 결과

- 한 모임의 변경은 한 번에 하나씩 처리된다. 정원이 30명이라 대기는 짧다.
- 코드를 아는 사람은 누구나 들어올 수 있다. 코드가 새면 모임장이 재발급해야 한다.
- `planning-service` 는 회원의 탈퇴를 알 수 없다. 모임장이 탈퇴하면 그 모임은 수정하거나 삭제할 수 없고, 탈퇴한 참여자도 정원을 차지한다.
- 모임을 삭제하면 참여자까지 지워지고 되돌릴 수 없다. 모임에 속한 데이터를 추가하는 PR 은 삭제 처리도 함께 넣어야 한다.

## 코드 위치

- `services/planning-service/src/main/kotlin/com/ieum/planning/domain/gathering/**`
- `services/planning-service/src/main/kotlin/com/ieum/planning/application/service/GatheringService.kt`
- `services/planning-service/src/main/kotlin/com/ieum/planning/application/service/GatheringAccess.kt`
- `services/planning-service/src/main/kotlin/com/ieum/planning/adapter/input/web/gathering/**`
- `services/planning-service/src/main/kotlin/com/ieum/planning/adapter/output/persistence/gathering/**`
