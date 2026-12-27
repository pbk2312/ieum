#!/usr/bin/env bash
# ws-lock.sh — 리뷰 workspace 세션 잠금
#
# 같은 PR 을 두 세션이 동시에 리뷰하면 기본 $WS 가 같아 산출물이 겹친다.
# 자동 분기는 하지 않는다 — 산출물이 어디로 갔는지 사람이 추적할 수 없게 되고,
# 의도적인 재개(resume)와 구분이 안 된다. **조용한 오동작을 시끄러운 실패로 바꾼다.**
#
# 사용법:
#   ws-lock.sh --acquire <ws> [--label <설명>] [--steal]
#   ws-lock.sh --release <ws>
#   ws-lock.sh --check   <ws>
#
# 종료 코드: 0 정상 / 2 다른 세션 점유·입력 오류
set -euo pipefail

MODE=""
WS=""
LABEL=""
STEAL=0

while [ $# -gt 0 ]; do
  case "$1" in
    --acquire) MODE="acquire"; WS="${2:?--acquire 에 workspace 경로 필요}"; shift 2 ;;
    --release) MODE="release"; WS="${2:?--release 에 workspace 경로 필요}"; shift 2 ;;
    --check)   MODE="check";   WS="${2:?--check 에 workspace 경로 필요}"; shift 2 ;;
    --label)   LABEL="${2:?--label 값 필요}"; shift 2 ;;
    --steal)   STEAL=1; shift ;;
    -h|--help) sed -n '2,13p' "$0"; exit 0 ;;
    *) echo "알 수 없는 인자: $1" >&2; exit 2 ;;
  esac
done

err()  { echo "[ws-lock] 오류: $*" >&2; }
info() { echo "[ws-lock] $*" >&2; }

[ -n "$MODE" ] || { err "--acquire / --release / --check 중 하나가 필요합니다."; exit 2; }

LOCK="$WS/.lock"

# .lock 값은 sed 로만 읽는다. source 하면 값 안의 $(...)·백틱이 실행된다
# (review-meta.env 와 같은 이유 — 여기 LABEL 에는 PR 제목이 들어갈 수 있다).
lock_get() { sed -n "s/^$1=//p" "$LOCK" 2>/dev/null | head -1 | tr -d '\r'; }

# ── 소유자 식별 ──────────────────────────────────────────────────────────────
# 잠금의 주인은 **claude 세션 프로세스**다. $PPID 를 그대로 쓰면 안 된다 —
# 그건 이 스크립트를 부른 일회용 셸이라 호출이 끝나는 순간 죽고, 다음 호출에서는
# 자기 잠금마저 stale 로 보인다. 조상을 거슬러 올라가 claude 를 찾는다.
proc_start() { ps -o lstart= -p "$1" 2>/dev/null | tr -s ' ' | sed 's/^ *//; s/ *$//'; }
# kill -0 은 남의 프로세스에 EPERM 을 내므로 살아있는 것을 죽었다고 판정한다. ps 로 본다.
alive() { [ -n "$1" ] && ps -p "$1" -o pid= >/dev/null 2>&1; }

session_pid() {
  local p="$$" pp cm hop=0
  while [ "$hop" -lt 12 ]; do
    read -r pp cm <<<"$(ps -o ppid=,comm= -p "$p" 2>/dev/null)"
    [ -n "$pp" ] || break
    case "${cm##*/}" in
      claude) printf '%s' "$p"; return 0 ;;
    esac
    [ "$pp" -gt 1 ] 2>/dev/null || break
    p="$pp"; hop=$((hop + 1))
  done
  # 못 찾으면 $PPID 로 물러선다. 보호가 약해질 뿐(항상 stale 로 보임)
  # 남의 세션을 잘못 막지는 않는다 — 안전한 방향의 실패다.
  printf '%s' "$PPID"
}

ME_PID=$(session_pid)
ME_START=$(proc_start "$ME_PID")

describe_owner() {
  local pid="$1" started="$2" label="$3" at="$4"
  echo "  소유자 : PID ${pid:-?}${label:+  ($label)}"
  echo "  시작   : ${at:-?}"
  if [ -n "$started" ]; then echo "  프로세스: $started"; fi
}

case "$MODE" in
  check)
    [ -f "$LOCK" ] || { echo "잠금 없음: $WS"; exit 0; }
    OWNER_PID=$(lock_get OWNER_PID)
    if [ -n "$OWNER_PID" ] && alive "$OWNER_PID"; then
      echo "잠김: $WS"
    else
      echo "잠김(소유자 종료됨 — stale): $WS"
    fi
    describe_owner "$OWNER_PID" "$(lock_get OWNER_START)" "$(lock_get LABEL)" "$(lock_get STARTED_AT)"
    exit 0
    ;;

  release)
    if [ ! -f "$LOCK" ]; then
      info "잠금이 없습니다 (이미 해제됨): $WS"
      exit 0
    fi
    rm -f "$LOCK"
    info "잠금 해제: $WS"
    exit 0
    ;;

  acquire)
    mkdir -p "$WS" || { err "workspace 를 만들 수 없습니다: $WS"; exit 2; }

    if [ -f "$LOCK" ]; then
      OWNER_PID=$(lock_get OWNER_PID)
      OWNER_START=$(lock_get OWNER_START)

      # 같은 세션의 재실행 — 재개 경로다. 조용히 이어받는다.
      if [ "$OWNER_PID" = "$ME_PID" ] && [ "$OWNER_START" = "$ME_START" ]; then
        exit 0
      fi

      if [ -n "$OWNER_PID" ] && alive "$OWNER_PID" \
         && { [ -z "$OWNER_START" ] || [ "$OWNER_START" = "$(proc_start "$OWNER_PID")" ]; }; then
        if [ "$STEAL" != 1 ]; then
          err "다른 세션이 이 workspace 를 쓰고 있습니다: $WS"
          describe_owner "$OWNER_PID" "$OWNER_START" "$(lock_get LABEL)" "$(lock_get STARTED_AT)" >&2
          echo "" >&2
          err "같은 대상을 따로 보려면 workspace 를 분리하세요:"
          err "  --workspace ${WS}-b"
          err "저쪽 세션이 이미 끝났다고 확신하면 --steal-lock 을 붙이세요."
          exit 2
        fi
        info "살아있는 잠금을 강제로 가져옵니다 (--steal): PID $OWNER_PID"
      else
        # PID 가 죽었거나, 같은 PID 를 다른 프로세스가 재사용 중이다.
        info "이전 세션의 잠금을 정리합니다 (소유자 종료됨: PID ${OWNER_PID:-?})."
      fi
    fi

    umask 077
    cat > "$LOCK" <<LOCK_EOF
OWNER_PID=$ME_PID
OWNER_START=$ME_START
STARTED_AT=$(date '+%Y-%m-%d %H:%M:%S')
LABEL=$LABEL
LOCK_EOF
    exit 0
    ;;
esac
