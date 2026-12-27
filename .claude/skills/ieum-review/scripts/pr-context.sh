#!/usr/bin/env bash
# pr-context.sh — PR 로컬 git 수집
#
# pr-refs.env (pr-fetch.sh 가 만든 것) 를 읽어 로컬에 코드를 확보하고
# diff / 파일 목록 / 커밋 목록을 만든다. **API 호출을 하지 않는다** — 순수 git 작업이라
# 같은 입력이면 항상 같은 결과가 나온다.
#
# 사용법: pr-context.sh [--workspace <디렉터리>] [--refs <경로>] [--oversize-bytes <N>]
#                       [--steal-lock]
#
# --workspace: 이번 실행의 산출물 디렉터리. 기본값은 _workspace/pr-{number}.
#   세션마다 달라야 병행 리뷰가 서로를 덮지 않는다.
# --steal-lock: 다른 세션이 잡고 있는 workspace 를 강제로 가져온다. 사람이 판단할 때만.
#
# 종료 코드: 0 정상 / 2 환경·입력 오류 / 3 리뷰할 변경 없음
set -euo pipefail

# WS(산출물 디렉터리)와 REFS 는 기본값을 여기서 정하지 않는다.
# PR_NUMBER 를 알아야 정해지는 값이라 아래에서 지연 결정한다.
WS=""
REFS=""
STEAL_LOCK=0
OVERSIZE_BYTES="${PATCH_OVERSIZE_BYTES:-400000}"

while [ $# -gt 0 ]; do
  case "$1" in
    --workspace)       WS="${2:?--workspace 값 필요}"; shift 2 ;;
    --refs)            REFS="${2:?--refs 값 필요}"; shift 2 ;;
    --oversize-bytes)  OVERSIZE_BYTES="${2:?--oversize-bytes 값 필요}"; shift 2 ;;
    --steal-lock)      STEAL_LOCK=1; shift ;;
    -h|--help)         sed -n '2,15p' "$0"; exit 0 ;;
    *) echo "알 수 없는 인자: $1" >&2; exit 2 ;;
  esac
done

err()  { echo "[pr-context] 오류: $*" >&2; }
warn() { echo "[pr-context] 경고: $*" >&2; }
info() { echo "[pr-context] $*" >&2; }

# ── env 안전 읽기 ────────────────────────────────────────────────────────────
# pr-refs.env 값은 GitHub 에서 온 신뢰 불가 데이터다. **source 하면 안 된다** —
# 값에 `$(...)` 나 백틱이 있으면 그대로 실행된다. sed 로 값만 뽑는다.
env_get() { sed -n "s/^$2=//p" "$1" 2>/dev/null | head -1 | tr -d '\r'; }

# --refs 가 없으면: --workspace 아래를 먼저 보고, 없으면 예전 평면 경로를 본다.
if [ -z "$REFS" ]; then
  if [ -n "$WS" ]; then
    REFS="$WS/pr-refs.env"
  else
    REFS="_workspace/pr-refs.env"
  fi
fi

[ -f "$REFS" ] || { err "$REFS 가 없습니다. 먼저 pr-fetch.sh 를 실행하세요."; exit 2; }

PR_NUMBER=$(env_get "$REFS" PR_NUMBER)
REPO_SLUG=$(env_get "$REFS" REPO_SLUG)
GH_HOST=$(env_get "$REFS" GH_HOST)
SOURCE_BRANCH=$(env_get "$REFS" SOURCE_BRANCH)
TARGET_BRANCH=$(env_get "$REFS" TARGET_BRANCH)
BASE_TIP_SHA=$(env_get "$REFS" BASE_TIP_SHA)

case "$PR_NUMBER" in
  ''|*[!0-9]*) err "PR_NUMBER 가 숫자가 아닙니다: '$PR_NUMBER'"; exit 2 ;;
esac
[ -n "$REPO_SLUG" ] || { err "REPO_SLUG 가 비어 있습니다."; exit 2; }
[ -n "$TARGET_BRANCH" ] || { err "TARGET_BRANCH 가 비어 있습니다."; exit 2; }

# ── 저장소 확인 ──────────────────────────────────────────────────────────────
source "$(cd "$(dirname "$0")" && pwd)/lib/github-common.sh"
err()  { echo "[pr-context] 오류: $*" >&2; }
gh_repo_guard || exit 2
cd "$REPO_ROOT"
gh_exclude_artifacts

# WS 확정. 기본값은 PR 별 디렉터리 — 이것이 병행 세션 격리의 핵심이다.
# (pr-fetch.sh 계열과 같은 디렉터리다. 파일명이 겹치지 않아 공존한다)
[ -n "$WS" ] || WS="_workspace/pr-${PR_NUMBER}"
case "$WS" in
  /*) err "--workspace 는 저장소 루트 기준 상대경로여야 합니다: $WS"; exit 2 ;;
esac

mkdir -p "$WS"

# ── 세션 잠금 ────────────────────────────────────────────────────────────────
# SKILL 이 pr-fetch.sh 앞에서 이미 걸었어도 같은 세션이면 무해하게 통과한다.
# 여기서 한 번 더 거는 이유: SKILL 이 잊어도 잠금은 걸리게 — 코드로 보장한다.
SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)
LOCK_ARGS=(--acquire "$WS" --label "review #${PR_NUMBER}")
if [ "$STEAL_LOCK" = 1 ]; then LOCK_ARGS+=(--steal); fi
"$SCRIPT_DIR/ws-lock.sh" "${LOCK_ARGS[@]}" || exit 2

# 성공해야 잠금을 남긴다 (뒤 단계가 이어받는다). exit 2/3 으로 끝나면 스스로 푼다.
LOCK_KEEP=0
release_lock_unless_keep() {
  [ "$LOCK_KEEP" = 1 ] || "$SCRIPT_DIR/ws-lock.sh" --release "$WS" >/dev/null 2>&1 || true
}
trap release_lock_unless_keep EXIT

gh_archive_previous_run "$WS"

# origin 이 PR 저장소와 같은지. 다르면 엉뚱한 코드를 리뷰하게 된다.
ORIGIN_URL=$(git remote get-url origin 2>/dev/null || true)
[ -n "$ORIGIN_URL" ] || { err "origin 리모트가 없습니다."; exit 2; }
lower() { printf '%s' "$1" | tr '[:upper:]' '[:lower:]'; }
ORIGIN_FULL=$(lower "$(_gh_norm_remote "$ORIGIN_URL")")
WANT_FULL=$(lower "$GH_HOST/$REPO_SLUG")
if [ "$ORIGIN_FULL" != "$WANT_FULL" ]; then
  err "현재 저장소가 PR 저장소와 다릅니다."
  err "  origin: $ORIGIN_FULL"
  err "  PR:     $WANT_FULL"
  exit 2
fi

# ── 로컬 코드 확보 ───────────────────────────────────────────────────────────
# FETCH_HEAD 를 쓰지 않는다. 중간에 다른 fetch 가 끼면 덮어써진다.
LOCAL_REF="refs/harness/pr-${PR_NUMBER}"

info "PR ref fetch: $LOCAL_REF"
PR_SRC="refs/pull/${PR_NUMBER}/head"
git fetch --quiet --force origin "${PR_SRC}:${LOCAL_REF}" 2>/dev/null \
  || git fetch --force origin "${PR_SRC}:${LOCAL_REF}" \
  || { err "PR head ref 를 가져오지 못했습니다 (${PR_SRC})."
       err "권한 또는 PR 번호를 확인하세요."; exit 2; }

info "타겟 브랜치 fetch: $TARGET_BRANCH"
git fetch --quiet origin "$TARGET_BRANCH" 2>/dev/null \
  || warn "origin/$TARGET_BRANCH fetch 실패 — 로컬 참조로 진행합니다."

git rev-parse --verify --quiet "$LOCAL_REF" >/dev/null \
  || { err "$LOCAL_REF 를 확인할 수 없습니다."; exit 2; }

# ── BASE_SHA 확정 ────────────────────────────────────────────────────────────
have_commit() { git cat-file -e "${1}^{commit}" 2>/dev/null; }

# GitHub 의 base oid 는 타겟 브랜치의 끝이지 분기점이 아니다. 분기점은 merge-base 로 구한다.
# 그대로 diff 하면 타겟 브랜치의 새 커밋이 반대 부호로 섞인다.
if [ -n "$BASE_TIP_SHA" ] && ! have_commit "$BASE_TIP_SHA"; then
  git fetch --quiet origin "$BASE_TIP_SHA" 2>/dev/null || true
fi
if [ "$(git rev-parse --is-shallow-repository)" = true ]; then
  info "shallow 저장소입니다. 전체 이력을 가져옵니다."
  git fetch --quiet --unshallow origin || { err "이력을 가져오지 못했습니다. git fetch --unshallow origin 을 실행하세요."; exit 2; }
fi
BASE_FALLBACK=""
if [ -n "$BASE_TIP_SHA" ] && have_commit "$BASE_TIP_SHA"; then
  TARGET_REF="$BASE_TIP_SHA"
else
  BASE_FALLBACK="merge-base"
  TARGET_REF="origin/${TARGET_BRANCH}"
  warn "base 커밋을 받지 못해 현재 $TARGET_REF 로 계산합니다."
fi
BASE_SHA=$(git merge-base "$TARGET_REF" "$LOCAL_REF" 2>/dev/null || true)
[ -n "$BASE_SHA" ] || { err "merge-base 계산 실패 ($TARGET_REF, $LOCAL_REF)."; exit 2; }

RANGE="${BASE_SHA}..${LOCAL_REF}"

# ── 읽기 루트 (워크트리) ─────────────────────────────────────────────────────
# 에이전트는 여기 아래 파일을 읽는다. 사용자가 작업 중인 브랜치를 건드리지 않는다.
READ_ROOT="$WS/tree"
HEAD_SHA_REF=$(git rev-parse "$LOCAL_REF")

setup_worktree() {
  if [ -d "$READ_ROOT" ]; then
    local cur
    cur=$(git -C "$READ_ROOT" rev-parse HEAD 2>/dev/null || true)
    if [ "$cur" = "$HEAD_SHA_REF" ] && [ -z "$(git -C "$READ_ROOT" status --porcelain 2>/dev/null)" ]; then
      info "기존 워크트리 재사용: $READ_ROOT"
      return 0
    fi
    info "기존 워크트리를 정리합니다: $READ_ROOT"
    if ! git worktree remove "$READ_ROOT" 2>/dev/null; then
      err "$READ_ROOT 워크트리를 정리하지 못했습니다 (변경된 파일이 있을 수 있음)."
      err "내용을 확인한 뒤 직접 정리하세요:"
      err "  git worktree remove --force $READ_ROOT"
      return 1
    fi
  fi
  git worktree add --quiet --detach "$READ_ROOT" "$LOCAL_REF" 2>/dev/null \
    || git worktree add --detach "$READ_ROOT" "$LOCAL_REF" \
    || { err "워크트리 생성 실패: $READ_ROOT"; return 1; }
  info "워크트리 생성: $READ_ROOT ($LOCAL_REF)"
}
setup_worktree || exit 2

# ── diff / 파일 목록 / 커밋 ──────────────────────────────────────────────────
git diff        "$RANGE" > "$WS/review-diff.patch"
git diff --stat "$RANGE" > "$WS/review-stat.txt"
git log         "$RANGE" --format='%h %s (%an)' > "$WS/review-commits.txt"

# -z NUL 구분: 'src/with space.py' 가 두 조각으로 쪼개지지 않게.
# --diff-filter=ACMR: 삭제된 파일은 읽을 수 없으므로 목록에서 뺀다 (diff 에는 남는다).
# ':(exclude)_workspace/': 하네스가 자기 산출물을 리뷰하지 않게.
git diff -z --name-only --diff-filter=ACMR "$RANGE" \
  -- . ':(exclude)_workspace/' \
  | tr '\0' '\n' | sed '/^$/d' | sort -u > "$WS/review-files.txt"

# 개수는 grep -c . 로 센다. wc -l 은 빈 문자열을 1로 센다.
FILE_COUNT=$(grep -c . "$WS/review-files.txt" || true)
COMMIT_COUNT=$(grep -c . "$WS/review-commits.txt" || true)
: "${FILE_COUNT:=0}" "${COMMIT_COUNT:=0}"

PATCH_BYTES=$(wc -c < "$WS/review-diff.patch" | tr -d ' ')
PATCH_OVERSIZE=0
if [ "$PATCH_BYTES" -gt "$OVERSIZE_BYTES" ]; then PATCH_OVERSIZE=1; fi

if [ "$PATCH_BYTES" -eq 0 ]; then
  err "리뷰할 변경이 없습니다. base(${BASE_SHA:0:12}) 와 PR head 가 같습니다."
  err "PR 이 이미 머지됐을 수 있습니다."
  exit 3
fi
if [ "$FILE_COUNT" -eq 0 ]; then
  warn "읽을 수 있는 변경 파일이 0개입니다 (삭제만 있는 PR일 수 있음). diff 는 남아 있습니다."
fi

# ── REVIEW_FILE (조용히 덮어쓰지 않는다) ─────────────────────────────────────
REVIEW_FILE="docs/review-pr-${PR_NUMBER}.md"
if [ -e "$REVIEW_FILE" ]; then
  n=2
  while [ -e "docs/review-pr-${PR_NUMBER}-r${n}.md" ]; do n=$((n + 1)); done
  REVIEW_FILE="docs/review-pr-${PR_NUMBER}-r${n}.md"
  info "기존 리뷰 문서가 있어 새 파일로 씁니다: $REVIEW_FILE"
fi

# ── review-meta.env ─────────────────────────────────────────────────────────
# pr-refs.env 의 모든 키를 그대로 이어받고 아래를 추가한다.
# 형식이 깨진 줄은 버린다 (신뢰 불가 입력이므로).
META="$WS/review-meta.env"
{
  grep -E '^[A-Za-z_][A-Za-z0-9_]*=' "$REFS" | tr -d '\r' \
    | grep -v -E '^(MODE|LOCAL_REF|READ_ROOT|WORKSPACE|FILE_COUNT|COMMIT_COUNT|PATCH_BYTES|PATCH_OVERSIZE|REVIEW_FILE|DATE|BASE_SHA|BASE_FALLBACK|HEAD_SHA)='
  echo "BASE_SHA=$BASE_SHA"
  echo "HEAD_SHA=$HEAD_SHA_REF"
  echo "BASE_FALLBACK=$BASE_FALLBACK"
  echo "MODE=pr"
  echo "LOCAL_REF=$LOCAL_REF"
  echo "WORKSPACE=$WS"
  echo "READ_ROOT=$READ_ROOT"
  echo "FILE_COUNT=$FILE_COUNT"
  echo "COMMIT_COUNT=$COMMIT_COUNT"
  echo "PATCH_BYTES=$PATCH_BYTES"
  echo "PATCH_OVERSIZE=$PATCH_OVERSIZE"
  echo "REVIEW_FILE=$REVIEW_FILE"
  echo "DATE=$(date +%Y-%m-%d)"
} > "$META"

LOCK_KEEP=1

# ── 요약 ────────────────────────────────────────────────────────────────────
# 마지막 명령이므로 조건식을 여기서 평가하지 않는다 (set -e 하에서 위험).
HEAD_SHORT=$(git rev-parse --short "$LOCAL_REF")
OVERSIZE_NOTE=""
if [ "$PATCH_OVERSIZE" = 1 ]; then OVERSIZE_NOTE=" (초과)"; fi

cat <<SUMMARY
[pr-context] 완료
  PR          : #${PR_NUMBER}  ${SOURCE_BRANCH:-?} → ${TARGET_BRANCH}
  base..head  : ${BASE_SHA:0:12}..${HEAD_SHORT}${BASE_FALLBACK:+  (base=merge-base 폴백)}
  변경 파일   : ${FILE_COUNT}개   커밋: ${COMMIT_COUNT}개   patch: ${PATCH_BYTES}B${OVERSIZE_NOTE}
  workspace   : ${WS}
  읽기 루트   : ${READ_ROOT}
  리뷰 문서   : ${REVIEW_FILE}
  메타        : ${META}

리뷰가 끝나면 워크트리를 정리하세요:
  git worktree remove ${READ_ROOT}
SUMMARY
