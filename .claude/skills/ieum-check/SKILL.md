---
name: ieum-check
description: IEUM 저장소 고유 규칙을 점검한다. 두 서비스의 공통 코드 동기화, Flyway 마이그레이션, 서비스 경계, ApiResponse 사용을 확인한다. "규칙 점검", "ieum 체크", 커밋·PR 전 확인에 사용. 일반 코드 리뷰는 /ieum-review 또는 /pr-review 를 쓴다.
argument-hint: "[--base <브랜치>]"
---

# IEUM 규칙 점검

코드를 고치지 않는다. 위반을 보고한다.

## 1. 기계 검사

저장소 루트에서 실행한다. 기준 브랜치를 받았으면 `--base` 로 넘긴다.

```bash
bash .claude/skills/ieum-check/check.sh
```

| 종료 코드 | 처리 |
|---|---|
| 0 | 2단계로 간다 |
| 1 | 위반 목록을 보고하고 2단계로 간다 |
| 2 | 오류를 보고한다. 기준 브랜치가 없으면 `git fetch origin` 을 안내한다 |

서비스마다 달라야 하는 값이 새로 생기면 `check.sh` 의 `as_planning` 에 추가한다. 검사를 끄지 않는다.

한 서비스에만 필요한 설정은 `<서비스 이름> 전용 시작` 과 `<서비스 이름> 전용 끝` 주석으로 감싼다. 예: `planning-service 전용 시작`. member-service 에서 주석을 끼울 수 없는 한 줄은 줄 끝에 `// member-service 전용` 을 붙인다. 두 서비스에 모두 필요한 변경에는 쓰지 않는다.

전용 블록의 내용은 두 서비스 비교에서 빠진다. `ieum.auth.jwt.issuer` 는 블록 안에 있지만 두 서비스가 같아야 하므로 `check.sh` 가 따로 비교한다. 값이 다르거나 없으면 위반이다.

## 2. 판단 검사

대상은 `git diff <기준 브랜치>...HEAD` 와 커밋하지 않은 변경이다. 기준 브랜치는 1단계와 같고 기본값은 `origin/dev` 다.

- **마이그레이션 동반**: `adapter/output/persistence` 의 Entity 를 추가하거나 바꿨으면 같은 서비스에 새 `db/migration/V<번호>__<설명>.sql` 이 있어야 한다. 컬럼, 타입, null 허용, 유니크 제약이 일치하는지 확인한다.
- **공통 응답**: 비즈니스 API 는 `ApiResponse` 를 반환해야 한다. Health API 는 예외다. 컨트롤러나 필터가 오류 본문을 직접 만들지 않는다.
- **서비스 간 참조**: 다른 서비스의 데이터는 ID 로만 저장하고 `application/port/output` 뒤의 HTTP 어댑터로 조회해야 한다.
- **제약 위반 응답**: 유니크 제약을 추가했으면 중복 요청이 500 이 아니라 `CONFLICT` 로 나가는지 확인한다.

`ArchitectureTest` 가 검사하는 의존 방향은 다시 점검하지 않는다.

## 3. 보고

위반마다 `파일:줄`, 규칙, 고칠 방법을 쓴다. 위반이 없으면 없다고 쓰고 확인한 항목을 적는다.
