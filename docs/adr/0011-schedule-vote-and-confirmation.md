# 0011. 일정 투표와 확정, 한국 시간 기준

- 상태: 채택
- 날짜: 2027-01-02

## 배경

모임의 약속 날짜를 함께 정해야 한다. 무엇에 투표하고 누가 결과를 정하는지, 날짜와 시간을 어느 시간대로 다룰지 정해야 한다.

## 결정

- 한 모임에 약속을 여러 개 둔다. 후보, 투표, 확정은 약속에 속한다. 약속은 참여자 누구나 만들고, 만든 사람과 모임장만 바꾸거나 지운다.
- 확정된 약속은 확정을 취소해야 지울 수 있다. 만든 사람이 모임장의 확정을 지우지 못하게 한다.
- 후보는 날짜와 선택 시간이다. 참여자 누구나 약속당 20개까지 올린다. 삭제는 올린 사람과 모임장만 한다.
- 참여자는 되는 후보에 모두 투표한다. 누가 투표했는지 모임 안에서 공개한다.
- 모임장이 후보 하나를 확정한다. 지난 날짜의 후보는 확정할 수 없다. 확정하면 후보와 투표를 바꿀 수 없다. 모임장이 확정을 취소하면 다시 열린다.
- 모임을 나가거나 내보낸 회원의 표는 모든 약속에서 반드시 지워야 한다. 그 회원이 올린 후보와 확정된 일정은 남긴다.
- 약속과 후보를 바꾸는 유스케이스는 [0010](0010-gathering-participation-and-access.md) 대로 모임 행을 먼저 잠가야 한다. 약속과 후보의 개수, 후보의 중복, 약속마다 확정이 하나뿐인 것은 이 잠금으로 지킨다.
- 약속의 날짜와 시간은 한국 시간이다. `DATE` 와 `TIME` 으로 저장하고 "오늘"은 `Asia/Seoul` 로 판단한다.
- `LocalDate` 와 `LocalTime` 컬럼은 반드시 `@JdbcTypeCode` 의 `LOCAL_DATE`, `LOCAL_TIME` 으로 매핑해야 한다.

## 대안

- 모임에 일정 하나만 두기: 다시 만나려면 모임을 새로 만들어 모두 초대해야 하고, 장소와 코스도 약속마다 달라 택하지 않았다.
- 약속 행만 잠그기: 나가기와 모임 삭제는 모임 행을 잠그므로 투표와 겹치면 나간 회원의 표가 남을 수 있어 택하지 않았다.
- 마감 시각에 자동 확정: 동점 규칙과 예약 작업이 필요해 택하지 않았다.
- 마감 뒤 모임장이 확정: 마감 설정과 연장 기능이 더 필요해 택하지 않았다.
- 후보마다 가능, 애매, 불가로 답하기: 입력이 많고 화면이 복잡해 택하지 않았다.
- 후보 하나만 선택: 표가 갈려 모두가 되는 날을 놓칠 수 있어 택하지 않았다.
- `hibernate.jdbc.time_zone` 제거: `Instant` 컬럼을 UTC 로 저장하는 설정이라 유지했다.

## 결과

- 한 번만 만나는 모임도 약속을 만들어야 일정을 정할 수 있다.
- 약속은 모임당 100개까지고 지난 약속도 센다.
- 투표하지 않은 참여자가 안 되는 것인지 아직 답하지 않은 것인지 구분할 수 없다.
- 모임장이 확정하지 않으면 일정은 정해지지 않는다. 모임장이 탈퇴한 모임은 일정을 확정하거나 확정을 취소할 수 없다.
- 해외에서 쓰는 모임도 한국 시간으로 입력해야 한다.
- 기본 매핑을 쓰면 서버 시간대에 따라 저장된 시각이 달라진다. `SchedulePersistenceTest` 가 세 시간대에서 DB 의 값을 확인한다.

## 코드 위치

- `services/planning-service/src/main/kotlin/com/ieum/planning/domain/meetup/**`
- `services/planning-service/src/main/kotlin/com/ieum/planning/application/service/MeetupService.kt`
- `services/planning-service/src/main/kotlin/com/ieum/planning/domain/schedule/**`
- `services/planning-service/src/main/kotlin/com/ieum/planning/application/service/ScheduleService.kt`
- `services/planning-service/src/main/kotlin/com/ieum/planning/application/service/GatheringAccess.kt`
- `services/planning-service/src/main/kotlin/com/ieum/planning/application/service/GatheringService.kt`
- `services/planning-service/src/main/kotlin/com/ieum/planning/adapter/input/web/meetup/**`
- `services/planning-service/src/main/kotlin/com/ieum/planning/adapter/output/persistence/meetup/**`
- `services/planning-service/src/main/kotlin/com/ieum/planning/adapter/input/web/schedule/**`
- `services/planning-service/src/main/kotlin/com/ieum/planning/adapter/output/persistence/schedule/**`
