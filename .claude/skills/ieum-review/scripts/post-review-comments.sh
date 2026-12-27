#!/usr/bin/env bash
# post-review-comments.sh — 리뷰 코멘트를 PR 에 등록
#
# 왜 스크립트인가:
#   게시는 되돌릴 수 없는 행위라 ⓐ 마커 기반 멱등성과 ⓑ 승인 게이트를 **코드로** 보장해야 한다.
#   프롬프트 지시로는 보장되지 않는다.
#
# 입력:  $WS/post-plan.json  (pr-commenter 가 만든 것)
#        $WS/review-meta.env
# 출력:  $WS/post-report.md, $WS/posted.json
#
# $WS(산출물 디렉터리)는 --plan 의 디렉터리에서 파생한다. 기본값은 _workspace.
#
# 사용법:
#   post-review-comments.sh              # 계획만 출력. 아무것도 등록하지 않는다
#   post-review-comments.sh --confirm    # 실제 등록
#
# 종료 코드: 0 정상(등록 또는 계획 출력) / 2 환경·입력 오류
set -euo pipefail

SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)
# shellcheck source=lib/github-common.sh
source "$SCRIPT_DIR/lib/github-common.sh"

PLAN="_workspace/post-plan.json"
META="_workspace/review-meta.env"
CONFIRM=0

while [ $# -gt 0 ]; do
  case "$1" in
    --confirm) CONFIRM=1; shift ;;
    --plan)    PLAN="${2:?--plan 값 필요}"; shift 2 ;;
    --meta)    META="${2:?--meta 값 필요}"; shift 2 ;;
    -h|--help) sed -n '2,22p' "$0"; exit 0 ;;
    *) echo "알 수 없는 인자: $1" >&2; exit 2 ;;
  esac
done

# 나머지 산출물은 계획 파일과 같은 디렉터리에 둔다.
# 이래야 --plan 하나만 바꿔도 실행 전체가 그 workspace 안에 머문다.
WS=$(dirname "$PLAN")

warn() { echo "[post-review] 경고: $*" >&2; }
info() { echo "[post-review] $*" >&2; }

command -v jq >/dev/null 2>&1 || { err "jq 가 필요합니다."; exit 2; }

# review-meta.env 값은 GitHub 에서 온 신뢰 불가 데이터다. source 하면 실행된다.
env_get() { sed -n "s/^$2=//p" "$1" 2>/dev/null | head -1 | tr -d '\r'; }

[ -f "$PLAN" ] || { err "$PLAN 이 없습니다. 먼저 pr-commenter 를 실행하세요."; exit 2; }
[ -f "$META" ] || { err "$META 가 없습니다."; exit 2; }
jq -e . "$PLAN" >/dev/null 2>&1 || { err "$PLAN 이 올바른 JSON 이 아닙니다."; exit 2; }

MODE=$(env_get "$META" MODE)
[ "$MODE" = "pr" ] || { err "MODE=$MODE 입니다. PR 모드가 아니면 등록할 대상이 없습니다."; exit 2; }

GH_HOST=$(env_get "$META" GH_HOST)
REPO_SLUG=$(env_get "$META" REPO_SLUG)
PR_NUMBER=$(env_get "$META" PR_NUMBER)
HEAD_SHA=$(env_get "$META" HEAD_SHA)
REVIEW_FILE=$(env_get "$META" REVIEW_FILE)
PR_WEB_URL=$(env_get "$META" PR_WEB_URL)

for v in GH_HOST REPO_SLUG PR_NUMBER HEAD_SHA; do
  eval "val=\${$v}"
  [ -n "$val" ] || { err "$META 에 $v 가 비어 있습니다."; exit 2; }
done
GH_HOST_NAME="$GH_HOST"

# 계획과 메타가 같은 리뷰 실행에서 나왔는지만 본다. PR 의 현재 head 는 등록 직전에 따로 확인한다.
PLAN_HEAD=$(jq -r '.head_sha // ""' "$PLAN")
if [ -n "$PLAN_HEAD" ] && [ "$PLAN_HEAD" != "$HEAD_SHA" ]; then
  err "계획의 head_sha 와 메타의 HEAD_SHA 가 다릅니다."
  err "  계획: $PLAN_HEAD"
  err "  메타: $HEAD_SHA"
  err "리뷰 이후 커밋이 바뀌었습니다. 리뷰를 다시 실행하세요."
  exit 2
fi

API="repos/${REPO_SLUG}"

COUNT=$(jq '.comments | length' "$PLAN")
HAS_SUMMARY=$(jq -r 'if (.summary_comment // "") == "" then "0" else "1" end' "$PLAN")

# ── 계획 출력 (항상) ─────────────────────────────────────────────────────────
echo "PR       : #${PR_NUMBER}  ${PR_WEB_URL}"
echo "판정     : $(jq -r '.verdict // "(없음)"' "$PLAN")"
echo "리뷰 문서: ${REVIEW_FILE:-(없음)}"
echo "head_sha : ${HEAD_SHA}"
echo "등록 예정: 인라인 ${COUNT}건$([ "$HAS_SUMMARY" = 1 ] && echo " + 요약 1건")"
echo
jq -r '.comments[] | "  - \(.finding_id) [\(.severity)] \(.file):\(.line)"' "$PLAN"
echo

if [ "$CONFIRM" != 1 ]; then
  cat >&2 <<GATE
[post-review] 계획만 출력했습니다. 아무것도 등록하지 않았습니다.

  실제로 등록하려면 --confirm 을 붙이세요:
    .claude/skills/ieum-review/scripts/post-review-comments.sh --plan $PLAN --meta $META --confirm

  등록은 되돌릴 수 없습니다. $WS/post-plan.md 를 먼저 확인하세요.
GATE
  exit 0
fi

if [ "$COUNT" -eq 0 ] && [ "$HAS_SUMMARY" != 1 ]; then
  info "등록할 코멘트가 없습니다."
  exit 0
fi

# ── 로그인 ────────────────────────────────────────────────────────────────────
gh_require_auth || exit 2

TMPDIR_RUN=$(mktemp -d)
cleanup() { rm -rf "$TMPDIR_RUN"; }
trap cleanup EXIT

# ── HTTP 헬퍼 ───────────────────────────────────────────────────────────────
http_post() { gh_call -X POST "$1" --input "$2"; }   # $1 경로, $2 본문 파일
http_get()  { gh_call "$1"; }

# ── PR 현재 head 확인 ───────────────────────────────────────────────────────
# 리뷰 뒤 푸시가 있었으면 인라인 위치가 예전 diff 기준이라 엉뚱한 줄에 붙는다.
http_get "${API}/pulls/${PR_NUMBER}"
if [ "$HTTP_CODE" != "200" ]; then
  err "PR 정보를 조회하지 못했습니다 (HTTP $HTTP_CODE). 현재 head 를 확인할 수 없어 등록하지 않습니다."
  exit 2
fi
CUR_HEAD=$(printf '%s' "$RESP" | jq -r '.head.sha // ""' 2>/dev/null || true)
if [ -z "$CUR_HEAD" ]; then
  err "PR 응답에 sha 가 없습니다. 현재 head 를 확인할 수 없어 등록하지 않습니다."
  exit 2
fi
if [ "$CUR_HEAD" != "$HEAD_SHA" ]; then
  err "리뷰 이후 PR 에 새 커밋이 올라왔습니다."
  err "  리뷰: $HEAD_SHA"
  err "  현재: $CUR_HEAD"
  err "리뷰를 다시 실행한 뒤 등록하세요."
  exit 2
fi

# ── 멱등성 확인 ①: 기존 코멘트의 마커 수집 ────────────────────────────────────
MARKERS="$TMPDIR_RUN/markers.txt"
: > "$MARKERS"
for ep in "pulls/${PR_NUMBER}/comments" "issues/${PR_NUMBER}/comments"; do
  gh_call --paginate "${API}/${ep}?per_page=100"
  if [ "$HTTP_CODE" != "200" ]; then
    err "기존 코멘트 조회 실패 (HTTP $HTTP_CODE). 중복을 확인할 수 없어 중단합니다."
    exit 2
  fi
  printf '%s' "$RESP" | jq -r '.[].body // ""' \
    | { grep -oE 'harness:[0-9a-fA-F]+:[A-Za-z0-9_.-]+' || true; } >> "$MARKERS"
done
info "기존 마커 $(grep -c . "$MARKERS" || true)개 확인"

# ── 멱등성 확인 ②: posted.json ──────────────────────────────────────────────
POSTED="$WS/posted.json"
[ -f "$POSTED" ] || echo '[]' > "$POSTED"

already_posted() { # $1 marker
  grep -qxF "$1" "$MARKERS" && return 0
  jq -e --arg m "$1" 'any(.[]; .marker == $m)' "$POSTED" >/dev/null 2>&1
}

record_posted() { # $1 marker, $2 finding_id, $3 kind, $4 note
  local tmp="$TMPDIR_RUN/posted.new"
  jq --arg m "$1" --arg f "$2" --arg k "$3" --arg n "$4" \
     '. + [{marker:$m, finding_id:$f, kind:$k, note:$n}]' "$POSTED" > "$tmp"
  mv "$tmp" "$POSTED"
}

# ── 등록 ────────────────────────────────────────────────────────────────────
REPORT="$WS/post-report.md"
{
  echo "# 코멘트 등록 결과"
  echo
  echo "- PR: #${PR_NUMBER} ${PR_WEB_URL}"
  echo "- head_sha: ${HEAD_SHA}"
  echo "- 실행: $(date '+%Y-%m-%d %H:%M:%S')"
  echo
  echo "| id | 위치 | 결과 | 비고 |"
  echo "|---|---|---|---|"
} > "$REPORT"

OK=0; SKIP=0; FALLBACK=0; FAIL=0

# seq 를 쓰지 않는다. macOS 의 `seq 0 -1` 은 빈 목록이 아니라 "0 -1" 을 낸다
# (COUNT=0 일 때 존재하지 않는 인덱스를 돌게 된다).
i=0
while [ "$i" -lt "$COUNT" ]; do
  IDX=$i
  i=$((i + 1))   # continue 앞에서 증가시켜 무한 루프를 막는다

  FID=$(jq -r ".comments[$IDX].finding_id" "$PLAN")
  FILE=$(jq -r ".comments[$IDX].file" "$PLAN")
  LINE=$(jq -r ".comments[$IDX].line" "$PLAN")
  BODY=$(jq -r ".comments[$IDX].body" "$PLAN")

  MARKER=$(printf '%s' "$BODY" | grep -oE 'harness:[0-9a-fA-F]+:[A-Za-z0-9_.-]+' | head -1 || true)
  if [ -z "$MARKER" ]; then
    # 마커 없는 코멘트는 다음 실행에서 중복을 걸러낼 수 없다. 등록하지 않는다.
    echo "| $FID | \`$FILE:$LINE\` | 거부 | 마커 없음 — 중복 방지 불가 |" >> "$REPORT"
    warn "$FID: 마커가 없어 등록하지 않았습니다."
    FAIL=$((FAIL + 1))
    continue
  fi

  if already_posted "$MARKER"; then
    echo "| $FID | \`$FILE:$LINE\` | 건너뜀 | 이미 등록됨 (\`$MARKER\`) |" >> "$REPORT"
    info "$FID: 이미 등록됨 — 건너뜀"
    SKIP=$((SKIP + 1))
    continue
  fi

  # 인라인 등록
  jq -n --arg body "$BODY" --arg head "$HEAD_SHA" --arg path "$FILE" --argjson line "$LINE" \
    '{body: $body, commit_id: $head, path: $path, line: $line, side: "RIGHT"}' \
    > "$TMPDIR_RUN/body.json"

  http_post "${API}/pulls/${PR_NUMBER}/comments" "$TMPDIR_RUN/body.json"

  case "$HTTP_CODE" in
    20*)
      echo "| $FID | \`$FILE:$LINE\` | 인라인 등록 | |" >> "$REPORT"
      info "$FID: 인라인 등록"
      record_posted "$MARKER" "$FID" "inline" ""
      OK=$((OK + 1))
      ;;
    422)
      # 줄이 diff 범위 밖이면 위치 지정이 거부된다. PR 전체 코멘트로 폴백한다.
      REASON=$(printf '%s' "$RESP" | jq -r '(.message // .error // "") | tostring' 2>/dev/null || true)
      warn "$FID: 인라인 등록 실패 (HTTP $HTTP_CODE) — 전체 코멘트로 폴백"
      FB_BODY="${BODY}

> ⚠️ \`${FILE}:${LINE}\` 에 인라인으로 달지 못해 PR 전체 코멘트로 남깁니다 (HTTP ${HTTP_CODE})."
      jq -n --arg body "$FB_BODY" '{body: $body}' > "$TMPDIR_RUN/body.json"
      http_post "${API}/issues/${PR_NUMBER}/comments" "$TMPDIR_RUN/body.json"
      case "$HTTP_CODE" in
        20*)
          echo "| $FID | \`$FILE:$LINE\` | 전체 코멘트 폴백 | 인라인 실패: ${REASON:0:80} |" >> "$REPORT"
          record_posted "$MARKER" "$FID" "fallback" "$REASON"
          FALLBACK=$((FALLBACK + 1))
          ;;
        *)
          echo "| $FID | \`$FILE:$LINE\` | **실패** | HTTP $HTTP_CODE — ${REASON:0:80} |" >> "$REPORT"
          warn "$FID: 폴백도 실패 (HTTP $HTTP_CODE)"
          FAIL=$((FAIL + 1))
          ;;
      esac
      ;;
    *)
      # 응답을 못 받았을 뿐 등록됐을 수 있다. 폴백하면 중복되므로 멈추고 재실행에 맡긴다.
      echo "| $FID | \`$FILE:$LINE\` | **실패** | HTTP $HTTP_CODE |" >> "$REPORT"
      warn "$FID: 등록 실패 (HTTP $HTTP_CODE)"
      FAIL=$((FAIL + 1))
      ;;
  esac
done

# ── 요약 코멘트 (마지막) ────────────────────────────────────────────────────
if [ "$HAS_SUMMARY" = 1 ]; then
  SBODY=$(jq -r '.summary_comment' "$PLAN")
  SMARKER=$(printf '%s' "$SBODY" | grep -oE 'harness:[0-9a-fA-F]+:[A-Za-z0-9_.-]+' | head -1 || true)
  if [ -z "$SMARKER" ]; then
    warn "요약 코멘트에 마커가 없어 등록하지 않았습니다."
    echo "| summary | (PR 전체) | 거부 | 마커 없음 |" >> "$REPORT"
    FAIL=$((FAIL + 1))
  elif already_posted "$SMARKER"; then
    info "요약 코멘트: 이미 등록됨 — 건너뜀"
    echo "| summary | (PR 전체) | 건너뜀 | 이미 등록됨 |" >> "$REPORT"
    SKIP=$((SKIP + 1))
  else
    jq -n --arg body "$SBODY" '{body: $body}' > "$TMPDIR_RUN/body.json"
    http_post "${API}/issues/${PR_NUMBER}/comments" "$TMPDIR_RUN/body.json"
    case "$HTTP_CODE" in
      20*) echo "| summary | (PR 전체) | 등록 | |" >> "$REPORT"
           info "요약 코멘트 등록"
           record_posted "$SMARKER" "summary" "summary" ""
           OK=$((OK + 1)) ;;
      *)   echo "| summary | (PR 전체) | **실패** | HTTP $HTTP_CODE |" >> "$REPORT"
           warn "요약 코멘트 등록 실패 (HTTP $HTTP_CODE)"
           FAIL=$((FAIL + 1)) ;;
    esac
  fi
fi

{
  echo
  echo "## 집계"
  echo
  echo "- 등록: ${OK}건"
  echo "- 폴백(전체 코멘트): ${FALLBACK}건"
  echo "- 건너뜀(이미 등록): ${SKIP}건"
  echo "- 실패: ${FAIL}건"
  echo
  echo "재실행해도 마커로 중복을 걸러낸다. 기록: \`${POSTED}\`"
} >> "$REPORT"

echo
echo "[post-review] 등록 ${OK} / 폴백 ${FALLBACK} / 건너뜀 ${SKIP} / 실패 ${FAIL}"
echo "[post-review] 보고서: $REPORT"

if [ "$FAIL" -gt 0 ]; then exit 2; fi
exit 0
