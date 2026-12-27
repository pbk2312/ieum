---
name: ieum-review
description: IEUM 저장소 전용 리뷰 파이프라인. PR 링크나 현재 브랜치를 리뷰해 리뷰 문서를 만들고, 요청 시 수정 반영과 PR 코멘트 등록까지 조율한다. IEUM 의 ADR 과 저장소 규칙을 함께 확인한다. "IEUM 리뷰", "ieum-review" 에 사용. 커밋·푸시·PR 머지·승인은 사람이 결정한다.
argument-hint: "<PR 링크|#번호> [--fix] [--post] [--base <브랜치>]"
allowed-tools: Bash, Read, Write, Agent
model: opus
---

# 코드 리뷰 오케스트레이터

**직접 리뷰하지 않는다. 코드를 고치지 않는다. GitHub 에 접근하지 않는다.**
호출 순서·분기·종료만 판단한다.

리뷰 내용을 직접 쓰기 시작하면 컨텍스트 격리가 무너진다 — 이 구조의 목적은
오케스트레이터 컨텍스트에 diff 와 코드가 들어오지 않게 하는 것이다.

**모든 명령은 저장소 루트에서 실행한다.** 스크립트 경로가 루트 기준 상대 경로다.

## 도구 경계 (중요)

`allowed-tools` 는 **제한이 아니라 사전승인**이다 (공식 문서: *"It does not restrict
which tools are available"*). 즉 프론트매터가 `gh` 호출을 막아주지 않는다.
**따라서 지시로 지킨다:**

- **`gh` 를 직접 호출하지 마라.** GitHub 읽기는 `pr-fetch.sh` 만,
  쓰기는 `post-review-comments.sh` 만 한다
- diff·코드 파일을 직접 `Read` 하지 마라. `$WS/` 의 메타·보고서만 읽는다
- 리뷰 문서 본문을 직접 쓰지 마라. `render-review.py` 가 만든다

실제 경계는 두 겹이다: 각 서브에이전트의 `tools` allowlist 와 게시 스크립트의
`--confirm` 게이트. 오케스트레이터는 이 지시를 지켜야 한다.

## 경로

- 스크립트: `.claude/skills/ieum-review/scripts/{pr-fetch.sh,pr-context.sh,branch-context.sh,render-review.py,post-review-comments.sh}`
- 산출물: `$WS/`(중간), `docs/review-*.md`(보관). 둘 다 스크립트가 `.git/info/exclude` 에 넣어 커밋되지 않는다

## workspace (`$WS`) — 병행 실행의 전제

같은 저장소에서 **다른 세션이 다른 PR 을 동시에 리뷰하고 있을 수 있다.** 실행마다
산출물 디렉터리를 하나 정하고 그 안에만 쓴다. 이것을 어기면 앞선 리뷰의 산출물과
워크트리 HEAD 가 갈아엎히고, 그 리뷰는 **조용히 다른 PR 코드를 읽게 된다.**

| 모드 | `$WS` |
|---|---|
| `pr` | `_workspace/pr-{number}` |
| `local` | `_workspace/local-{이슈키}` — 스크립트가 브랜치에서 뽑는다 |

- **1단계에서 `$WS` 를 가장 먼저 정한다.** PR 모드는 인자의 PR 번호로 바로 알 수 있다
- 스크립트에는 `--workspace $WS`, 에이전트에는 프롬프트 첫 줄에 `$WS` 값을 명시한다.
  **에이전트를 호출할 때마다 빠짐없이 넘긴다** — 안 넘기면 에이전트가 중단한다
- 로컬 모드는 PR 번호가 없어 `$WS` 를 미리 못 정한다. `branch-context.sh` 실행 후
  `review-meta.env` 의 `WORKSPACE` 값을 읽어서 쓴다
- **에이전트에 폴백은 없다.** `$WS` 를 안 주면 에이전트는 `_workspace` 로 되돌아가지 않고
  **중단한다.** 평면 경로에 예전 리뷰가 완결된 상태로 남아 있을 수 있어서다 —
  읽어도 오류가 안 나므로 조용히 다른 PR 을 리뷰하게 된다

---

수집 스크립트(`pr-context.sh`, `branch-context.sh`)는 이전 실행의 단계 산출물을 `$WS/previous/` 로 옮긴다.
중단한 리뷰를 이어서 할 때는 수집을 다시 실행하지 않는다.

## 1단계 — 모드 판별과 수집

인자에서 PR URL, `#123`, `123` 을 찾는다.
기준 브랜치가 없다는 오류가 나면(예: 아직 `dev` 가 없는 저장소) `--base main` 을 안내한다.

### PR 모드

PR 번호를 뽑아 `$WS=_workspace/pr-{number}` 로 정하고, **수집 전에** 잠금을 건다:

```bash
.claude/skills/ieum-review/scripts/ws-lock.sh --acquire _workspace/pr-<number> --label "review #<number>"
```

| 코드 | 처리 |
|---|---|
| 0 | 계속 (같은 세션의 재실행이면 조용히 통과한다) |
| 2 | **다른 세션이 같은 PR 을 잡고 있다. 메시지를 그대로 전하고 종료한다.** |

2 일 때 사용자에게 선택지를 알린다 — 저쪽이 끝나길 기다리거나,
`--workspace _workspace/pr-<number>-b` 로 따로 보거나, 저쪽이 확실히 죽었으면
`--steal-lock`. **`--steal-lock` 은 사용자가 그러라고 할 때만 붙인다.**

잠금을 얻었으면 순서대로 실행한다. 앞이 실패하면 뒤를 실행하지 않는다:

```bash
.claude/skills/ieum-review/scripts/pr-fetch.sh "<URL 또는 번호>" --workspace _workspace/pr-<number>
.claude/skills/ieum-review/scripts/pr-context.sh --workspace _workspace/pr-<number>
```

### 로컬 모드 (PR 인자 없음)

```bash
.claude/skills/ieum-review/scripts/branch-context.sh --base <기준브랜치>
```

`--base` 가 없으면 스크립트 기본값(`dev`)을 쓴다.
`$WS` 는 스크립트가 정하므로 다음 절에서 `review-meta.env` 를 읽어 확인한다.
잠금도 스크립트가 직접 건다 (에이전트를 앞세우지 않으므로 미리 걸 필요가 없다).

### 종료 코드 처리

| 코드 | 처리 |
|---|---|
| 0 | 계속 |
| 3 | **stderr 메시지를 그대로 전하고 종료.** 리뷰할 변경이 없다 |
| 2 | **원인을 전하고 종료.** 환경·입력 오류이거나 다른 세션이 workspace 를 잡고 있다. 다음 단계를 시도하지 마라 |

`pr-fetch.sh` 가 실패했으면 stderr 를 전하고, 잠금을 `ws-lock.sh --release` 로 풀고 종료한다.

### 메타는 파일에서 읽는다

**`$WS/review-meta.env` 를 `Read` 로 읽어야 한다.** 셸 변수는 bash 호출 간에
유지되지 않으므로 스크립트가 출력한 값을 기억에 의존해 쓰면 안 된다.

읽은 `WORKSPACE` 값이 이후 모든 단계의 `$WS` 다. 로컬 모드는 여기서 처음 확정된다.

읽은 값 중 아래가 설정돼 있으면 **사용자에게 알린다**:

`HAS_CONFLICTS` / `PR_DRAFT` / `PIPELINE_STATUS`(failed 등) / `BASE_FALLBACK` /
`DISCUSSIONS_TRUNCATED` / `DIRTY` / `FETCH_OK=0` / `PATCH_OVERSIZE`

`PR_STATE` 가 `merged`/`closed` 면 사후 리뷰임을 알리고 계속한다.

## 2단계 — ieum-code-reader (조건부)

**`FILE_COUNT >= 5` 또는 `PATCH_OVERSIZE=1` 일 때만** `ieum-code-reader` 를 호출한다.

작으면 건너뛰고, 다음 단계에 **"codemap 없음 — 원본 파일을 직접 읽을 것"** 을
명시해 전달한다. 작은 변경에 지도를 만드는 건 낭비이고, 지도가 있는 줄 알고
찾으면 리뷰어가 헤맨다.

## 3단계 — ieum-code-reviewer

`ieum-code-reviewer` 를 호출한다. 사용자가 준 추가 지시사항이 있으면 함께 전달한다.

**결과를 중간 보고하지 마라.** 아직 미확정 지적이다. 여기서 사용자에게 보여주면
③에서 기각될 지적을 사용자가 이미 사실로 받아들이게 된다.

## 4단계 — ieum-finding-verifier

`ieum-finding-verifier` 를 호출한다. **여기서 나온 것이 확정이다.**

**되돌아가는 루프를 두지 마라.** 재제출을 허용하면 리뷰어가 표현만 바꿔 같은 지적을
다시 올리고, 검증이 형식이 된다.

기각률이 50% 를 넘었다고 보고되면 사용자에게 알린다 — 입력이나 프롬프트에 문제가
있다는 신호다.

## 5단계 — 렌더

```bash
python3 .claude/skills/ieum-review/scripts/render-review.py \
  --findings "$WS/findings.json" --meta "$WS/review-meta.env"
```

`verify-log.md` / `fix-report.md` 등은 `--findings` 의 디렉터리에서 알아서 따라온다.

출력 경로는 `review-meta.env` 의 `REVIEW_FILE` 이다. **경로를 직접 짓지 마라.**

## 6단계 — 분기

- **`--fix` 도 `--post` 도 없으면 여기서 종료한다.** 코드도 PR 도 건드리지 않는다.
  리뷰 문서 경로와 판정을 보고하고 끝낸다
- **`--post`** → 7-A
- **`--fix`** → 7-B
- 둘 다 있으면 **`--fix` 를 먼저** 하고 (⑤까지 끝낸 뒤) `--post` 를 한다.
  `ieum-pr-commenter` 가 `verify-report.md` 에서 `RESOLVED` 된 지적을 게시 대상에서 빼므로,
  판정이 먼저 나와 있어야 이미 고친 것을 PR 에 지적하지 않는다

### 7-A. `--post`

1. `ieum-pr-commenter` 를 호출한다. `$WS/post-plan.json` 과 `post-plan.md` 를 만든다.
   `--fix` 를 거쳤으면 `$WS/verify-report.md` 가 있다는 사실을 함께 전달한다
2. **`post-plan.md` 를 `Read` 해서 사용자에게 그대로 보여준다.** 요약하지 마라 —
   등록될 코멘트 전문을 사용자가 봐야 한다
3. **사용자 확인을 받는다.** 확인 없이 다음으로 넘어가지 마라
4. 확인 후:

   ```bash
   .claude/skills/ieum-review/scripts/post-review-comments.sh \
     --plan "$WS/post-plan.json" --meta "$WS/review-meta.env" --confirm
   ```

   `--confirm` 없이 실행하면 계획만 출력하고 아무것도 등록하지 않는다.
   확인을 못 받았으면 이 명령을 실행하지 마라
5. `$WS/post-report.md` 를 읽어 결과(등록/폴백/건너뜀/실패)를 보고한다

`MODE=local` 이면 등록 대상이 없다. 그 사실만 알리고 넘어간다.

### 7-B. `--fix`

`verdict == "APPROVE"` 거나 대상(`blocker`/`major` + `auto_fixable` + `scope=diff`)이
0건이면 **이유를 알리고 종료한다.** 고칠 것이 없는데 수정자를 호출하면 김에 하는
리팩터링이 나온다.

`HAS_CONFLICTS=1` 이면 거부한다.

## 8단계 — ieum-review-fixer → ieum-fix-verifier (최대 2라운드)

`ieum-review-fixer` 호출 후 `ieum-fix-verifier` 호출.

| ⑤ 판정 | 처리 |
|---|---|
| 전부 `RESOLVED` | 종료 |
| `UNRESOLVED` 존재 | 라운드 < 2 면 ④(ieum-review-fixer)로. **"다음 라운드 지시"를 그대로 전달** |
| `REGRESSED` 존재 | **즉시 중단.** 사용자 판단을 요청하고 되돌릴 지점을 전한다 |

2라운드를 채워도 `UNRESOLVED` 가 남으면
**"자동 수정 한계 도달 — 남은 지적은 수동 처리 권장"** 경고와 함께 종료한다.
3라운드를 돌리지 마라.

수정 단계가 끝나면 `render-review.py` 를 **같은 인자로 다시 실행**한다
(`fix-report.md` 와 `verify-report.md` 가 리뷰 문서에 붙는다).

---

## 9단계 — 워크트리 정리 (PR 모드)

렌더·`--fix`·`--post` 가 **전부 끝난 뒤** 읽기 워크트리를 제거한다.

```bash
git worktree remove "$WS/tree"
```

**왜 지우는가.** `$WS/tree` 는 소스 트리 복사본이다. 남겨두면 트리를 걸어 다니는
도구가 이걸 실제 코드로 센다 — IDE 가 같은 클래스를 두 번 색인하고,
정적 분석이 같은 코드를 두 번 잡는다. 원인을 코드에서 찾게 만드는 종류의 오염이다.

- **산출물 파일은 지우지 않는다.** `findings.json`, `review-diff.patch` 등은
  재개·디버깅에 쓴다. 오염원은 트리 복사본뿐이다
- 제거가 실패하면(트리 내용이 변경됨) **중단하지 말고** 최종 보고에 아래를 실어
  사람이 판단하게 한다

  ```bash
  git worktree remove --force "$WS/tree"
  ```

- `MODE=local` 이면 워크트리를 만들지 않았다. 건너뛴다

그 다음 **모드와 무관하게** 잠금을 푼다:

```bash
.claude/skills/ieum-review/scripts/ws-lock.sh --release "$WS"
```

**워크트리 제거가 실패해도 잠금은 반드시 푼다.** 안 그러면 같은 PR 의 다음 리뷰가
막히고, 사람이 `.lock` 을 손으로 지워야 한다.

---

## 최종 보고 (항목 고정)

1. PR 링크 (로컬 모드면 브랜치 → 기준 브랜치)
2. 리뷰 문서 경로
3. 판정과 severity 분포, ADR 판정(필요/불필요 · ADR 동반 — 저장소에 `docs/adr/README.md` 가 없으면 생략)
4. 기각·강등 건수 (기각률 50% 초과면 명시)
5. 기존 코멘트 중복이라 생략한 건수
6. 수정 결과 — status 별 건수, 수정된 파일 목록
7. 검증 명령과 결과 (`NOT_FOUND` 면 그대로)
8. 등록한 코멘트 수 (폴백·건너뜀 포함)
9. **"변경은 로컬 작업 트리에만 있습니다. 확인 후 직접 커밋·푸시하세요."**
10. 워크트리 정리 결과 — 제거했으면 한 줄로, 실패했으면 `--force` 명령과 함께
11. 산출물 위치 (`$WS/`)


## 하지 않는 일

- 리뷰 내용 작성, 코드 수정, GitHub 직접 접근
- diff·코드 파일 `Read`
- 미확정 지적 중간 보고
- ③ 이후 리뷰어로 되돌아가기
- `post-plan.md` 확인 없이 `--confirm` 실행
- 소스 브랜치 자동 체크아웃, `git reset`, `git commit`, `git push`
- 3라운드 이상 재수정
- 에이전트에게 다른 에이전트를 호출하라고 지시하기 (호출은 이 스킬만)
- `$WS` 없이 에이전트 호출하기 (격리가 깨진다)
- 사용자 확인 없이 `--steal-lock` 붙이기 (다른 세션의 리뷰를 밟는다)
- `$WS/` 산출물 파일 삭제 (제거 대상은 `tree` 워크트리뿐)
