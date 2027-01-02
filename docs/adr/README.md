# ADR (Architecture Decision Record)

구조와 정책을 왜 그렇게 정했는지 결정마다 한 건씩 남긴다. 코드와 `README.md` 는 "무엇"을 담고 ADR 은 "왜"를 담는다.

## 목록

| 번호 | 결정 | 상태 |
|---|---|---|
| [0001](0001-service-split-and-db-ownership.md) | 서비스 2개 분리와 서비스별 DB 소유 | 채택 |
| [0002](0002-hexagonal-architecture-with-archunit.md) | 헥사고날 아키텍처와 ArchUnit 검사 | 채택 |
| [0003](0003-no-common-module.md) | 공통 모듈을 두지 않고 중복 허용 | 채택 |
| [0004](0004-flyway-schema-management.md) | Flyway 로 서비스별 스키마 관리 | 채택 |
| [0005](0005-temporary-member-identification.md) | 인증 도입 전 임시 회원 식별 | 대체됨 (0007) |
| [0006](0006-member-withdrawal-policy.md) | 탈퇴 회원의 ID 보존과 비식별화 | 채택 |
| [0007](0007-naver-login-and-jwt.md) | 네이버 로그인과 자체 JWT 인증 | 채택 |
| [0008](0008-react-vite-frontend.md) | React 와 Vite 로 프론트엔드 구성 | 채택 |
| [0009](0009-planning-access-token-verification.md) | planning-service 의 Access Token 직접 검증 | 채택 |
| [0010](0010-gathering-participation-and-access.md) | 모임 참여와 권한, 동시성 제어 | 채택 |
| [0011](0011-schedule-vote-and-confirmation.md) | 일정 투표와 확정, 한국 시간 기준 | 채택 |
| [0012](0012-place-vote-with-map-link.md) | 장소 투표, 직접 입력과 네이버 지도 링크 | 채택 |

## 언제 쓰는가

다음 중 하나라도 해당하면 ADR 을 반드시 써야 한다.

- 서비스 경계, 서비스 간 통신 방식, 데이터 소유권을 정하거나 바꾼다
- 계층 구조, 의존 방향, `ArchitectureTest` 의 규칙을 바꾼다
- 저장소, 메시지 브로커, 프레임워크 같은 기술을 새로 들이거나 교체한다
- 인증·인가 방식을 정하거나 바꾼다
- 여러 코드가 따라야 하는 정책을 정한다. 예: 오류 응답 형식, 트랜잭션, 재시도, 동시성 제어
- 기존 ADR 의 결정과 다르게 구현한다

다음은 ADR 을 쓰지 않는다.

- 이미 채택한 결정을 따르는 기능 추가
- 버그 수정, 리팩터링, 이름 변경, 버전 올리기(동작과 정책이 같을 때)
- 되돌리는 비용이 작은 클래스 내부의 선택

## 리뷰에서 판정하기

1. 변경한 파일과 관련된 ADR 을 "코드 위치" 절에서 찾는다.
2. 관련 ADR 의 "결정"을 바꾸면 `바꿈`, 지키면 `따름`, 상관없으면 `무관` 이다.
3. "언제 쓰는가"에 해당하면 `필요` 다. 필요한데 같은 PR 에 ADR 이 없으면 머지하지 않는다.
4. 기존 결정을 바꾸는 PR 은 새 ADR 을 추가하고 이전 ADR 의 상태를 `대체됨 (NNNN)` 으로 바꿔야 한다.

## 작성 규칙

- 파일 이름은 `NNNN-영문-제목.md` 다. 번호는 1씩 늘리고 다시 쓰지 않는다.
- 채택한 ADR 의 본문은 절대 고쳐서는 안 된다. 상태, 코드 위치, 오탈자만 고칠 수 있다.
- 검토하지 않은 대안을 지어내지 않는다. 기록이 없으면 "기록 없음"이라고 쓴다.
- 상태는 `제안`, `채택`, `대체됨 (NNNN)` 중 하나다.

## 템플릿

```markdown
# NNNN. 결정 제목

- 상태: 제안
- 날짜: YYYY-MM-DD

## 배경
## 결정
## 대안
## 결과
## 코드 위치
```
