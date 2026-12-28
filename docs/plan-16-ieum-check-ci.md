# ieum-check 를 CI 에 연결

## Context

`.claude/skills/ieum-check/check.sh` 는 두 서비스의 공통 코드 동기화, 마이그레이션, 서비스 경계를 검사한다.
지금은 사람이 실행할 때만 동작한다. 실행을 잊으면 위반이 그대로 머지된다.
모든 PR 에서 자동으로 실행하고, 위반이 있으면 머지를 막는다.

## 1. 이슈와 브랜치

1. 이슈를 만든다. 제목은 "ieum-check 를 CI 에서 실행", 라벨은 `enhancement`, 본문은 기능 템플릿(목적, 할 일, 완료 조건)을 따른다
2. `origin/dev` 에서 `chore/<이슈번호>-ieum-check-ci` 브랜치를 만든다
3. 이 계획을 `docs/plan-<이슈번호>-ieum-check-ci.md` 로 저장한다

PR #15 를 기다리지 않는다. `dev` 에 이미 `check.sh` 가 있고 이번 작업은 이 파일을 고치지 않는다.
PR #15 가 머지되면 issuer 검사도 CI 에서 함께 실행된다.

## 2. `.github/workflows/ci.yml`

`ieum-check` 잡을 추가한다.

```yaml
  ieum-check:
    runs-on: ubuntu-24.04
    timeout-minutes: 5
    steps:
      - uses: actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1 # v7.0.1
        with:
          persist-credentials: false
          # 머지된 마이그레이션의 변경을 찾으려면 기준 커밋까지의 이력이 필요하다
          fetch-depth: 0
      - name: 저장소 규칙 검사
        env:
          BASE: ${{ github.event_name == 'pull_request' && format('origin/{0}', github.base_ref) || github.event.before }}
        run: .claude/skills/ieum-check/check.sh --base "${BASE}"
```

- PR 은 대상 브랜치와 비교한다. `dev` → `main` PR 은 `origin/main` 이 기준이다
- 푸시는 푸시 직전 커밋과 비교한다. `origin/dev` 를 쓰면 자기 자신과 비교하게 된다
- 기준 값은 `env` 로 넘긴다. 브랜치 이름이 셸 코드로 해석되지 않는다

`ci-result` 의 `needs`, `env`, 결과 판정에 `ieum-check` 를 추가한다. 머지 필수 검사는 `ci-result` 하나이므로 ruleset 은 바꾸지 않는다.

## 3. `README.md`

"CI" 절의 검사 표에 `ieum-check` 행을 추가한다.

ADR 은 쓰지 않는다. ADR 0003 이 정한 검사를 자동으로 실행할 뿐 정책을 바꾸지 않는다.

## 4. 커밋, 푸시, PR

- 커밋: `docs: ieum-check CI 연결 계획 추가 (#N)`, `chore: CI 에서 ieum-check 실행 (#N)`
- 바꾼 파일만 스테이징한다. 기존 미추적 파일은 넣지 않는다
- 푸시하고 PR 템플릿에 맞춰 `dev` 로 PR 을 만든다
- 머지는 하지 않는다. 사용자가 결정한다

## 검증

- 스크래치 복제본에서 확인한다
  - 위반이 없으면 종료 코드 0 이다
  - 공통 파일을 한쪽만 바꾸면 1 이다
  - 머지된 마이그레이션을 바꾸고 커밋하면 1 이다. 기준은 PR 방식(`origin/dev`)과 푸시 방식(직전 커밋)을 각각 쓴다
- 워크플로를 YAML 파서로 읽어 문법을 확인한다. `actionlint` 가 있으면 함께 실행한다
- PR 의 CI 에서 `ieum-check` 와 `ci-result` 가 성공하고, 로그에 `기준: origin/dev` 가 나오는지 확인한다. Ubuntu 의 awk, sed 에서 동작하는지도 여기서 확인된다
