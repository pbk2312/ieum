# 0012. 장소 투표, 직접 입력과 네이버 지도 링크

- 상태: 채택
- 날짜: 2027-01-02

## 배경

약속의 장소를 함께 정해야 한다. 장소 정보를 어디서 얻고, 일정 투표와 어떻게 연결할지 정해야 한다. 후보는 약속이 끝난 뒤에도 남아야 한다.

## 결정

- 장소의 이름은 회원이 직접 쓴다. 네이버 지도 링크와 메모는 선택이다.
- 링크는 `https` 이고 호스트가 `naver.me`, `map.naver.com`, `m.map.naver.com`, `m.place.naver.com` 중 하나와 정확히 같아야 한다. 포트와 사용자 정보가 있으면 거부한다.
- 서버는 링크에 절대 접속해서는 안 된다.
- 링크가 같으면 같은 장소다. 둘 다 링크가 없으면 대소문자를 구분하지 않고 이름으로 비교한다.
- 일정과 장소는 따로 확정한다. 둘 중 하나라도 확정된 약속은 지울 수 없다.
- 권한, 공개 범위, 후보 20개 제한, 나간 회원의 표 삭제는 [0011](0011-schedule-vote-and-confirmation.md) 의 일정과 같다. 바꾸는 유스케이스는 [0010](0010-gathering-participation-and-access.md) 대로 모임 행을 먼저 잠가야 한다.
- 장소는 일정과 별도의 도메인과 테이블로 둔다.

## 대안

- 네이버 지역 검색 API: 검색 결과의 서버 보관을 이력 조회 목적 최대 21일로 제한하는 약관 문구가 있어 택하지 않았다. 약관 전문과 지역 검색에 적용되는지는 확인하지 못했다.
- 카카오 키워드 검색 API: 장소명을 저장해 투표 후보로 쓰는 것을 허용하지 않는다는 데브톡 답변이 있어 택하지 않았다.
- 일정과 장소의 공통 투표 모듈: 기존 테이블을 이전해야 하고 중복, 정렬, 날짜 규칙이 달라 택하지 않았다.

## 결과

- 외부 API 키와 호출 한도가 필요 없다.
- 좌표와 주소가 없어 지도 표시와 이동 거리 계산은 할 수 없다. 코스를 설계할 때 다시 정해야 한다.
- `naver.me` 는 네이버의 단축 주소라서 지도가 아닌 네이버 페이지로 갈 수도 있다. 링크가 그 장소를 가리키는지는 확인하지 않는다.
- 같은 장소라도 단축 주소와 원래 주소로 올리면 중복으로 보지 않는다.
- 투표와 확정 규칙이 일정과 장소 두 곳에 있다.

## 코드 위치

- `services/planning-service/src/main/kotlin/com/ieum/planning/domain/place/**`
- `services/planning-service/src/main/kotlin/com/ieum/planning/application/service/PlaceService.kt`
- `services/planning-service/src/main/kotlin/com/ieum/planning/application/service/MeetupService.kt`
- `services/planning-service/src/main/kotlin/com/ieum/planning/application/service/GatheringService.kt`
- `services/planning-service/src/main/kotlin/com/ieum/planning/adapter/input/web/place/**`
- `services/planning-service/src/main/kotlin/com/ieum/planning/adapter/output/persistence/place/**`
