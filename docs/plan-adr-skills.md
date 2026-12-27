# ADR 과 IEUM 프로젝트 스킬

## Context

IEUM 에는 결정 기록(ADR)이 없고, 결정 이유가 작업 계획 문서에 섞여 있다. 전역 `/pr-review` 는 `docs/adr/README.md` 가 있으면 ADR 필요 여부까지 판정한다. 첫 기능 구현 전에 ADR, IEUM 규칙 점검 스킬, 저장소용 리뷰 파이프라인을 만든다.

## 방식 (사용자 선택)

| 방식 | 장단점 | 선택 |
|---|---|---|
| 리뷰 파이프라인만 복제 + IEUM 점검 스킬 | 클론만으로 리뷰 가능. 전역과 두 벌 관리 | **선택** |
| 전역 하네스 전부 복제 (약 4,300줄) | 흐름이 같아지지만 관리 부담이 큼 | 제외 |
| 복제 안 함 | 가장 작지만 다른 PC 에서 리뷰 불가 | 제외 |

제약:
- 저장소가 **공개**다. 복제한 하네스는 누구나 볼 수 있다.
- 같은 이름이면 스킬은 개인 것이, 에이전트는 프로젝트 것이 우선한다. 따라서 스킬과 에이전트 이름에 모두 `ieum-` 을 붙인다. 그래야 전역 `/pr-review` 가 그대로 동작한다.

## 1. ADR

`docs/adr/`
- `README.md`: `언제 쓰는가`, `리뷰에서 판정하기` 절(전역 리뷰어가 이 제목을 읽는다), 템플릿(상태, 배경, 결정, 대안, 결과, 코드 위치), 대체 규칙
- `0001-service-split-and-db-ownership.md`
- `0002-hexagonal-architecture-with-archunit.md`
- `0003-no-common-module.md`
- `0004-flyway-schema-management.md`

근거는 `docs/plan-init-project.md`, `docs/plan-4-flyway.md`, `README.md` 에서만 가져온다. 기록에 없는 대안은 지어내지 않고 "기록 없음"으로 쓴다.

## 2. `ieum-check` 스킬

`.claude/skills/ieum-check/{SKILL.md, check.sh}`

`check.sh` (결정적 검사, 위반 시 exit 1):
- 두 서비스의 공통 파일이 이름 치환 후 같은가. 허용 차이(설명, DB 환경변수, 포트)는 목록으로 둔다
- 기준 브랜치(`origin/dev`)에 있는 마이그레이션을 수정·삭제하지 않았는가
- 마이그레이션 번호가 1부터 연속인가
- 다른 서비스의 패키지·DB 이름을 참조하지 않는가
- Compose 와 `MySqlTestConfiguration` 의 MySQL 버전이 같은가

`SKILL.md` (판단 검사): Entity 변경에 마이그레이션 동반, 비즈니스 API 와 오류 응답의 `ApiResponse` 사용.
`ArchitectureTest` 가 이미 검사하는 규칙은 넣지 않는다.

## 3. `ieum-review` 파이프라인

원본은 `~/.claude` 이고 수정하지 않는다.

| 원본 | 대상 |
|---|---|
| `skills/pr-review/SKILL.md` | `.claude/skills/ieum-review/SKILL.md` |
| `scripts/{pr-fetch,pr-context,branch-context,ws-lock,post-review-comments}.sh`, `render-review.py`, `lib/github-common.sh` | `.claude/skills/ieum-review/scripts/` |
| `rules/kotlin-spring.md` | `.claude/skills/ieum-review/kotlin-spring.md` |
| `agents/{code-reader,code-reviewer,finding-verifier,review-fixer,fix-verifier,pr-commenter}.md` | `.claude/agents/ieum-<이름>.md` |

바꾸는 것:
- 홈 폴더의 `~/.claude/...` 절대 경로를 저장소 루트 기준 상대 경로로 바꾼다
- 스킬·에이전트 이름과 상호 참조에 `ieum-` 을 붙인다
- `ieum-code-reviewer` 에 `ieum-check` 규칙을 읽는 절을 추가한다

스크립트는 `dirname "$0"` 로 서로를 찾으므로 로직은 바꾸지 않는다.

## 4. 문서

- `README.md`: ADR 위치와 두 스킬 사용법
- `.gitignore`: `.claude/settings.local.json`
- `docs/plan-adr-skills.md`: 이 계획

## 범위 밖

git·test 커맨드, 답글·감사 에이전트, 훅 복제. CI 에 `check.sh` 연결.

## 작업 순서

1. PR #5 상태를 확인한다. 머지됐으면 `origin/dev`, 아니면 `feat/4-flyway` 에서 `chore/adr-skills` 를 만든다
2. ADR → `ieum-check` → `ieum-review` → 문서
3. 로컬 작업 트리까지만 만든다. 커밋·푸시·PR 은 사용자가 요청할 때 한다

## 검증

- `check.sh`: 현재 코드에서 exit 0. 스크래치 복사본에서 공통 파일 차이, 마이그레이션 수정, 번호 건너뜀을 만들어 각각 exit 1 확인
- 복제 파일: `grep -rnE '/Users/|~/\.claude' .claude` 결과 없음, 토큰·비밀값 검색 결과 없음
- `bash -n` 과 `python3 -m py_compile` (산출물은 스크래치에 둔다)
- `/ieum-review --base dev` 를 한 번 실행해 `ieum-` 에이전트가 호출되고 리뷰 문서에 "ADR 판정"이 나오는지 확인한다. PR 에는 게시하지 않는다
- `/skills` 에 `ieum-check`, `ieum-review` 와 전역 `pr-review` 가 함께 보이는지 확인 (새 세션, 사용자 확인)
