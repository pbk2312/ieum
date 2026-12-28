#!/usr/bin/env bash
# IEUM 저장소 규칙 중 기계적으로 판정할 수 있는 것을 검사한다.
# 사용: check.sh [--base <브랜치>]   종료 코드: 0 통과 / 1 위반 / 2 실행 오류
set -euo pipefail

BASE=origin/dev
while [ $# -gt 0 ]; do
    case "$1" in
        --base) BASE="${2:?--base 에 브랜치가 필요합니다}"; shift 2 ;;
        *) echo "알 수 없는 인자: $1" >&2; exit 2 ;;
    esac
done

cd "$(git rev-parse --show-toplevel)"
git rev-parse -q --verify "${BASE}^{commit}" >/dev/null || { echo "기준 브랜치가 없습니다: $BASE" >&2; exit 2; }

failed=0
fail() { echo "위반: $*"; failed=1; }

member=services/member-service
planning=services/planning-service

# 전용 블록의 시작과 끝이 번갈아 나오지 않으면 뒤의 내용이 모두 비교에서 빠진다
has_paired_markers() {
    awk -v service="$2" '
        index($0, service " 전용 시작") { if (open) bad = 1; open = 1 }
        index($0, service " 전용 끝") { if (!open) bad = 1; open = 0 }
        END { exit (bad || open) }
    ' "$1"
}

without_planning_only() {
    sed -e '/planning-service 전용 시작/,/planning-service 전용 끝/d' "$1"
}

# 1. 두 서비스의 공통 파일. 서비스마다 달라야 하는 값은 먼저 같게 맞춘다
as_planning() {
    sed -e '/member-service 전용 시작/,/member-service 전용 끝/d' \
        -e '/\/\/ member-service 전용$/d' \
        -e 's/member-service/planning-service/g' -e 's/com\.ieum\.member/com.ieum.planning/g' \
        -e 's/MemberService/PlanningService/g' -e 's/Member Service/Planning Service/g' \
        -e 's/MEMBER_DB_/PLANNING_DB_/g' -e 's/ieum_member/ieum_planning/g' -e 's/8081/8082/g' \
        -e 's/회원, 인증, 사용자 정보/모임, 장소, 코스, 일정, 투표/g' "$1"
}

shared_files() {
    local root="$1" name="$2"
    (cd "$root" && {
        printf '%s\n' build.gradle.kts Dockerfile src/main/resources/application.yml \
            src/main/resources/application-local.yml src/test/resources/application-test.yml \
            "src/main/kotlin/com/ieum/$name/config/OpenApiConfig.kt" \
            "src/test/kotlin/com/ieum/$name/ApplicationConfigTest.kt" \
            "src/test/kotlin/com/ieum/$name/FlywayMigrationTest.kt"
        for dir in "src/main/kotlin/com/ieum/$name/adapter/input/web" \
            "src/main/kotlin/com/ieum/$name/domain/exception" \
            "src/test/kotlin/com/ieum/$name/adapter/input/web" \
            "src/test/kotlin/com/ieum/$name/support" \
            "src/test/kotlin/com/ieum/$name/architecture"; do
            [ -d "$dir" ] && find "$dir" -name '*.kt'
        done
        true
    })
}

# 기능 코드는 서비스마다 다르므로 web 아래에서는 common, Health, AuthExceptionHandler 만 비교한다
is_shared() {
    case "$1" in
        */adapter/input/web/common/*|*/adapter/input/web/Health*) return 0 ;;
        */adapter/input/web/auth/AuthExceptionHandler.kt) return 0 ;;
        */adapter/input/web/*) return 1 ;;
        *) return 0 ;;
    esac
}

while IFS= read -r file; do
    is_shared "$file" || continue
    other=$(printf '%s' "$file" | sed 's#com/ieum/member/#com/ieum/planning/#')
    if [ ! -f "$planning/$other" ]; then
        fail "planning-service 에 없는 공통 파일: $other"
    elif ! has_paired_markers "$member/$file" member-service; then
        fail "member-service 전용 블록의 시작과 끝이 맞지 않음: $file"
    elif ! has_paired_markers "$planning/$other" planning-service; then
        fail "planning-service 전용 블록의 시작과 끝이 맞지 않음: $other"
    elif ! diff -q <(as_planning "$member/$file") <(without_planning_only "$planning/$other") >/dev/null; then
        fail "두 서비스의 내용이 다름: $file"
    fi
done < <(shared_files "$member" member)

while IFS= read -r file; do
    is_shared "$file" || continue
    other=$(printf '%s' "$file" | sed 's#com/ieum/planning/#com/ieum/member/#')
    [ -f "$member/$other" ] || fail "member-service 에 없는 공통 파일: $other"
done < <(shared_files "$planning" planning)

# 2. 기준 브랜치에 있는 마이그레이션은 바꾸지 않는다
merge_base=$(git merge-base "$BASE" HEAD)
changed=$(git diff --no-renames --name-only --diff-filter=MD "$merge_base" -- 'services/*/src/main/resources/db/migration/*.sql')
for file in $changed; do
    fail "머지된 마이그레이션을 수정하거나 삭제함: $file"
done

# 3. 마이그레이션 번호는 1부터 연속이어야 한다
for service in "$member" "$planning"; do
    for file in $(find "$service/src/main/resources/db/migration" -name 'V*.sql' 2>/dev/null); do
        [[ ${file##*/} =~ ^V[0-9]+__.+\.sql$ ]] || fail "마이그레이션 이름은 V<정수>__<설명>.sql 이어야 함: $file"
    done
    expected=1
    for version in $(find "$service/src/main/resources/db/migration" -name 'V*__*.sql' 2>/dev/null |
        sed -nE 's#.*/V([0-9]+)__[^/]*$#\1#p' | sort -n); do
        if [ "$version" -ne "$expected" ]; then
            fail "$service 마이그레이션 번호가 ${expected} 이어야 하는데 ${version} 임"
            break
        fi
        expected=$((expected + 1))
    done
done

# 4. 다른 서비스의 패키지와 DB 를 참조하지 않는다
if grep -rnE 'com\.ieum\.planning|ieum_planning|PLANNING_DB_' "$member/src"; then
    fail "member-service 가 planning-service 를 직접 참조함"
fi
if grep -rnE 'com\.ieum\.member|ieum_member|MEMBER_DB_' "$planning/src"; then
    fail "planning-service 가 member-service 를 직접 참조함"
fi

# 5. 테스트와 Compose 의 MySQL 버전
compose_image=$(grep -oE 'mysql:[0-9]+\.[0-9]+\.[0-9]+' docker-compose.yml | head -1 || true)
[ -n "$compose_image" ] || fail "docker-compose.yml 에서 MySQL 이미지를 찾지 못함"
for service in "$member" "$planning"; do
    grep -rqF "\"$compose_image\"" "$service/src/test/kotlin" ||
        fail "$service 테스트의 MySQL 버전이 Compose($compose_image)와 다름"
done

# 6. 토큰의 issuer. 전용 블록 안에 있어 1번 비교에서 빠진다
issuer_of() {
    awk '
        /^ *(#|$)/ { next }
        { depth = (match($0, /[^ ]/) - 1) / 2; key[depth] = $1 }
        depth == 3 && key[0] key[1] key[2] key[3] == "ieum:auth:jwt:issuer:" {
            sub(/^ *issuer: */, ""); print; exit
        }
    ' "$1/src/main/resources/application.yml"
}
member_issuer=$(issuer_of "$member" || true)
planning_issuer=$(issuer_of "$planning" || true)
[ -n "$member_issuer" ] || fail "$member 의 application.yml 에서 ieum.auth.jwt.issuer 를 찾지 못함"
[ -n "$planning_issuer" ] || fail "$planning 의 application.yml 에서 ieum.auth.jwt.issuer 를 찾지 못함"
if [ -n "$member_issuer" ] && [ -n "$planning_issuer" ] && [ "$member_issuer" != "$planning_issuer" ]; then
    fail "두 서비스의 ieum.auth.jwt.issuer 가 다름: member-service($member_issuer), planning-service($planning_issuer)"
fi

[ "$failed" = 0 ] && echo "ieum-check 통과 (기준: $BASE)"
exit "$failed"
