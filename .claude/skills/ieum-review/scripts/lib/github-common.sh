# GitHub PR 스크립트 공용 함수. source 해서 사용한다.
#
#   source "$(dirname "$0")/lib/github-common.sh"
#   gh_repo_guard          # git 저장소 확인. 홈 폴더 저장소면 거부
#   gh_parse_pr "$INPUT"   # GH_HOST_NAME / REPO_SLUG / PR_NUMBER / API 설정
#   gh_require_auth        # gh 로그인 확인
#
# 토큰은 gh 가 키체인에서 읽는다. 스크립트는 토큰을 다루지 않는다.

err() { echo "오류: $*" >&2; }

# 홈 폴더가 git 저장소면 git init 을 빠뜨린 프로젝트가 홈 저장소로 인식된다.
gh_repo_guard() {
  REPO_ROOT=$(git rev-parse --show-toplevel 2>/dev/null || true)
  if [ -z "$REPO_ROOT" ]; then
    err "git 저장소 안에서 실행해야 합니다."
    return 2
  fi
  if [ "$REPO_ROOT" = "$(cd "$HOME" && pwd -P)" ]; then
    err "현재 저장소 루트가 홈 폴더($REPO_ROOT)입니다. 프로젝트 폴더에서 git init 을 먼저 실행하세요."
    return 2
  fi
}

# 리뷰 산출물이 커밋에 섞이지 않게 로컬 제외 목록에 넣는다. .gitignore 는 건드리지 않는다.
gh_exclude_artifacts() {
  local f p
  f=$(git rev-parse --git-path info/exclude)
  mkdir -p "$(dirname "$f")"
  for p in '/_workspace/' '/docs/review-*.md' '/docs/test-review-*.md'; do
    grep -qxF "$p" "$f" 2>/dev/null || printf '%s\n' "$p" >> "$f"
  done
}

# 이전 실행의 단계 산출물이 남아 있으면 새 finding id 가 옛 판정과 섞인다. 지우지 않고 옮긴다
gh_archive_previous_run() {
  local ws="$1" dest="" f
  for f in codemap.md findings-raw.json findings.json verify-log.md verify-findings-note.md \
           fix-report.md verify-report.md post-plan.json post-plan.md post-report.md; do
    [ -e "$ws/$f" ] || continue
    if [ -z "$dest" ]; then
      dest="$ws/previous/$(date +%Y%m%d-%H%M%S)-$$"
      mkdir -p "$dest"
    fi
    mv "$ws/$f" "$dest/"
  done
}

_gh_norm_remote() {  # git@host:o/r.git, ssh://git@host/o/r.git, https://host/o/r.git → host/o/r
  printf '%s' "$1" | sed -E \
    -e 's#^[a-zA-Z][a-zA-Z0-9+.-]*://##' -e 's#^[^@/]*@##' \
    -e 's#^([^:/]+):([0-9]+/)?#\1/#' -e 's#\.git/?$##' -e 's#/+$##'
}

# 입력: PR URL, "#123", "123"
gh_parse_pr() {
  local input="$1" origin
  if [[ "$input" =~ ^https?://([^/]+)/([^/]+/[^/]+)/pull/([0-9]+)([/?#].*)?$ ]]; then
    GH_HOST_NAME="${BASH_REMATCH[1]}"
    REPO_SLUG="${BASH_REMATCH[2]}"
    PR_NUMBER="${BASH_REMATCH[3]}"
  elif [[ "$input" =~ ^#?([0-9]+)$ ]]; then
    PR_NUMBER="${BASH_REMATCH[1]}"
    origin=$(git remote get-url origin 2>/dev/null || true)
    [ -n "$origin" ] || { err "origin 리모트가 없습니다. PR 링크 전체를 입력하세요."; return 2; }
    origin=$(_gh_norm_remote "$origin")
    GH_HOST_NAME="${origin%%/*}"
    REPO_SLUG="${origin#*/}"
  else
    err "PR 링크 또는 번호가 아닙니다: $input"
    return 2
  fi
  API="repos/$REPO_SLUG"
}

gh_require_auth() {
  command -v gh >/dev/null 2>&1 || { err "gh 가 필요합니다: brew install gh"; return 2; }
  command -v jq >/dev/null 2>&1 || { err "jq 가 필요합니다: brew install jq"; return 2; }
  gh auth status --hostname "$GH_HOST_NAME" >/dev/null 2>&1 \
    || { err "GitHub 로그인이 필요합니다: gh auth login --hostname $GH_HOST_NAME"; return 2; }
}

# gh api 래퍼. 성공이면 HTTP_CODE=200, 실패면 실제 상태 코드(모르면 000)를 담는다.
#   gh_call <gh api 인자...>  → RESP, HTTP_CODE
gh_call() {
  local e; e=$(mktemp)
  if RESP=$(gh api --hostname "$GH_HOST_NAME" "$@" 2>"$e"); then
    HTTP_CODE=200
  else
    HTTP_CODE=$(grep -oE 'HTTP [0-9]{3}' "$e" | head -1 | cut -d' ' -f2 || true)
    [ -n "$HTTP_CODE" ] || HTTP_CODE=000
    [ -n "$RESP" ] || RESP=$(jq -n --rawfile m "$e" '{message:$m}')
  fi
  rm -f "$e"
}
