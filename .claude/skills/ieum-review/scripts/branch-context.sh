#!/usr/bin/env bash
# branch-context.sh — 로컬 브랜치 수집 (PR 없이 쓸 때)
#
# pr-context.sh 와 **같은 이름의 산출물**을 만들고 MODE=local 을 기록한다.
# 그래야 에이전트를 하나도 고치지 않고 입력만 바꿔 끼울 수 있다.
#
# 사용법: branch-context.sh [--workspace <디렉터리>] [--base <브랜치>] [--oversize-bytes <N>]
#                          [--steal-lock]
#
# --workspace: 이번 실행의 산출물 디렉터리. 기본값은 _workspace/local-{이슈키}.
#   세션마다 달라야 병행 리뷰가 서로를 덮지 않는다.
# --steal-lock: 다른 세션이 잡고 있는 workspace 를 강제로 가져온다. 사람이 판단할 때만.
#
# 종료 코드: 0 정상 / 2 환경·입력 오류 / 3 리뷰할 변경 없음
set -euo pipefail

BASE_BRANCH="dev"
# WS 는 이슈 키를 알아야 정해지므로 아래에서 지연 결정한다.
WS=""
STEAL_LOCK=0
OVERSIZE_BYTES="${PATCH_OVERSIZE_BYTES:-400000}"

while [ $# -gt 0 ]; do
  case "$1" in
    --workspace)       WS="${2:?--workspace 값 필요}"; shift 2 ;;
    --base)            BASE_BRANCH="${2:?--base 값 필요}"; shift 2 ;;
    --oversize-bytes)  OVERSIZE_BYTES="${2:?--oversize-bytes 값 필요}"; shift 2 ;;
    --steal-lock)      STEAL_LOCK=1; shift ;;
    -h|--help)         sed -n '2,14p' "$0"; exit 0 ;;
    *) echo "알 수 없는 인자: $1" >&2; exit 2 ;;
  esac
done

err()  { echo "[branch-context] 오류: $*" >&2; }
warn() { echo "[branch-context] 경고: $*" >&2; }
info() { echo "[branch-context] $*" >&2; }

source "$(cd "$(dirname "$0")" && pwd)/lib/github-common.sh"
err()  { echo "[branch-context] 오류: $*" >&2; }
gh_repo_guard || exit 2
cd "$REPO_ROOT"
gh_exclude_artifacts

BRANCH=$(git branch --show-current)
[ -n "$BRANCH" ] || { err "detached HEAD 입니다. 브랜치를 체크아웃하세요."; exit 2; }

# ── 기준 브랜치 ──────────────────────────────────────────────────────────────
# fetch 실패는 치명적이지 않다. 로컬 참조로 진행한다.
FETCH_OK=1
git fetch --quiet origin "$BASE_BRANCH" 2>/dev/null || FETCH_OK=0
if [ "$FETCH_OK" = 0 ]; then
  warn "origin/$BASE_BRANCH fetch 실패 — 로컬 참조로 진행합니다 (기준이 오래됐을 수 있음)."
fi

BASE_REF="origin/${BASE_BRANCH}"
git rev-parse --verify --quiet "$BASE_REF" >/dev/null || BASE_REF="$BASE_BRANCH"
git rev-parse --verify --quiet "$BASE_REF" >/dev/null \
  || { err "기준 브랜치를 찾을 수 없습니다: $BASE_BRANCH (origin/$BASE_BRANCH 도 없음)"; exit 2; }

# **merge-base 를 기준으로 삼는다.**
# git diff base..HEAD (2-dot) 를 쓰면 내가 건드린 적 없는 기준 브랜치 쪽 커밋까지
# 반대 부호로 끌려온다.
MERGE_BASE=$(git merge-base "$BASE_REF" HEAD 2>/dev/null || true)
[ -n "$MERGE_BASE" ] || { err "merge-base 계산 실패 ($BASE_REF, HEAD). 공통 조상이 없습니다."; exit 2; }

RANGE="${MERGE_BASE}..HEAD"

# ── 워킹트리 상태 ────────────────────────────────────────────────────────────
DIRTY=0
if [ -n "$(git status --porcelain)" ]; then
  DIRTY=1
  warn "커밋되지 않은 변경이 있습니다. 수집은 커밋된 내용(${MERGE_BASE:0:12}..HEAD) 기준입니다."
fi

# ── 이슈 키 추출 ─────────────────────────────────────────────────────────────
# #123 → feature/123-x → PROJ-123 → 브랜치명 slug
# docs/review-.md 가 생기면 안 된다.
extract_key() {
  local b="$1" k
  k=$(printf '%s' "$b" | grep -oE '#[0-9]+' | head -1 | tr -d '#')
  if [ -n "$k" ]; then printf '%s' "$k"; return; fi

  k=$(printf '%s' "$b" | grep -oE '(^|/)[0-9]+([-_]|$)' | head -1 | tr -cd '0-9')
  if [ -n "$k" ]; then printf '%s' "$k"; return; fi

  k=$(printf '%s' "$b" | grep -oE '[A-Z][A-Z0-9]+-[0-9]+' | head -1)
  if [ -n "$k" ]; then printf '%s' "$k"; return; fi

  k=$(printf '%s' "$b" | tr '[:upper:]' '[:lower:]' \
        | sed -E 's#[^a-z0-9]+#-#g; s#^-+##; s#-+$##' | cut -c1-40)
  if [ -n "$k" ]; then printf '%s' "$k"; return; fi

  printf '%s' "branch"
}
ISSUE_KEY=$(extract_key "$BRANCH")

# ── workspace 확정 ───────────────────────────────────────────────────────────
# 이슈별로 나눠야 같은 저장소에서 병행 리뷰가 서로를 덮지 않는다.
[ -n "$WS" ] || WS="_workspace/local-${ISSUE_KEY}"
case "$WS" in
  /*) err "--workspace 는 저장소 루트 기준 상대경로여야 합니다: $WS"; exit 2 ;;
esac
mkdir -p "$WS"

# ── 세션 잠금 ────────────────────────────────────────────────────────────────
# SKILL 이 잊어도 잠금은 걸리게 — $WS 전달과 달리 이건 코드로 보장한다.
SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)
LOCK_ARGS=(--acquire "$WS" --label "review ${BRANCH}")
if [ "$STEAL_LOCK" = 1 ]; then LOCK_ARGS+=(--steal); fi
"$SCRIPT_DIR/ws-lock.sh" "${LOCK_ARGS[@]}" || exit 2

# 성공해야 잠금을 남긴다. exit 2/3 으로 끝나면 스스로 푼다.
LOCK_KEEP=0
release_lock_unless_keep() {
  [ "$LOCK_KEEP" = 1 ] || "$SCRIPT_DIR/ws-lock.sh" --release "$WS" >/dev/null 2>&1 || true
}
trap release_lock_unless_keep EXIT

gh_archive_previous_run "$WS"

# ── diff / 파일 목록 / 커밋 ──────────────────────────────────────────────────
git diff        "$RANGE" > "$WS/review-diff.patch"
git diff --stat "$RANGE" > "$WS/review-stat.txt"
git log         "$RANGE" --format='%h %s (%an)' > "$WS/review-commits.txt"

git diff -z --name-only --diff-filter=ACMR "$RANGE" \
  -- . ':(exclude)_workspace/' \
  | tr '\0' '\n' | sed '/^$/d' | sort -u > "$WS/review-files.txt"

FILE_COUNT=$(grep -c . "$WS/review-files.txt" || true)
COMMIT_COUNT=$(grep -c . "$WS/review-commits.txt" || true)
: "${FILE_COUNT:=0}" "${COMMIT_COUNT:=0}"

PATCH_BYTES=$(wc -c < "$WS/review-diff.patch" | tr -d ' ')
PATCH_OVERSIZE=0
if [ "$PATCH_BYTES" -gt "$OVERSIZE_BYTES" ]; then PATCH_OVERSIZE=1; fi

if [ "$PATCH_BYTES" -eq 0 ]; then
  err "리뷰할 변경이 없습니다. $BRANCH 가 $BASE_REF 와 같습니다 (merge-base ${MERGE_BASE:0:12})."
  exit 3
fi
if [ "$FILE_COUNT" -eq 0 ]; then
  warn "읽을 수 있는 변경 파일이 0개입니다 (삭제만 있을 수 있음). diff 는 남아 있습니다."
fi

# ── REVIEW_FILE ─────────────────────────────────────────────────────────────
REVIEW_FILE="docs/review-${ISSUE_KEY}.md"
if [ -e "$REVIEW_FILE" ]; then
  n=2
  while [ -e "docs/review-${ISSUE_KEY}-r${n}.md" ]; do n=$((n + 1)); done
  REVIEW_FILE="docs/review-${ISSUE_KEY}-r${n}.md"
  info "기존 리뷰 문서가 있어 새 파일로 씁니다: $REVIEW_FILE"
fi

# ── review-meta.env ─────────────────────────────────────────────────────────
META="$WS/review-meta.env"
cat > "$META" <<META_EOF
MODE=local
BRANCH=$BRANCH
ISSUE_KEY=$ISSUE_KEY
SOURCE_BRANCH=$BRANCH
TARGET_BRANCH=$BASE_BRANCH
BASE_REF=$BASE_REF
BASE_SHA=$MERGE_BASE
BASE_FALLBACK=merge-base
HEAD_SHA=$(git rev-parse HEAD)
START_SHA=
LOCAL_REF=HEAD
WORKSPACE=$WS
READ_ROOT=.
FETCH_OK=$FETCH_OK
DIRTY=$DIRTY
FILE_COUNT=$FILE_COUNT
COMMIT_COUNT=$COMMIT_COUNT
PATCH_BYTES=$PATCH_BYTES
PATCH_OVERSIZE=$PATCH_OVERSIZE
REVIEW_FILE=$REVIEW_FILE
DATE=$(date +%Y-%m-%d)
META_EOF

LOCK_KEEP=1

HEAD_SHORT=$(git rev-parse --short HEAD)
OVERSIZE_NOTE=""
if [ "$PATCH_OVERSIZE" = 1 ]; then OVERSIZE_NOTE=" (초과)"; fi
DIRTY_NOTE=""
if [ "$DIRTY" = 1 ]; then DIRTY_NOTE="  (워킹트리 변경 있음)"; fi

cat <<SUMMARY
[branch-context] 완료
  브랜치      : ${BRANCH} → ${BASE_BRANCH}${DIRTY_NOTE}
  이슈 키     : ${ISSUE_KEY}
  workspace   : ${WS}
  base..head  : ${MERGE_BASE:0:12}..${HEAD_SHORT}  (merge-base 기준)
  변경 파일   : ${FILE_COUNT}개   커밋: ${COMMIT_COUNT}개   patch: ${PATCH_BYTES}B${OVERSIZE_NOTE}
  읽기 루트   : 저장소 루트
  리뷰 문서   : ${REVIEW_FILE}
  메타        : ${META}
SUMMARY
