#!/usr/bin/env bash
# .env 의 빈 JWT_PRIVATE_KEY, JWT_PUBLIC_KEY 를 새 RSA 키로 채운다. 키는 화면에 출력하지 않는다.
# 사용: generate-jwt-keys.sh [.env 경로]
set -euo pipefail

env_file="${1:-$(cd "$(dirname "$0")/../.." && pwd)/.env}"
[ -f "$env_file" ] || { echo "파일이 없습니다: $env_file. 먼저 .env.example 을 복사합니다." >&2; exit 1; }

existing=0
for name in JWT_PRIVATE_KEY JWT_PUBLIC_KEY; do
    if grep -qE "^$name=." "$env_file"; then existing=$((existing + 1)); fi
done
if [ "$existing" -eq 2 ]; then
    echo "JWT 키가 이미 있어 바꾸지 않았습니다. 새로 만들려면 두 값을 모두 비웁니다."
    exit 0
fi
if [ "$existing" -eq 1 ]; then
    echo "JWT 키가 하나만 있습니다. $env_file 의 두 값을 모두 비우고 다시 실행합니다." >&2
    exit 1
fi

umask 077
work_dir=$(mktemp -d)
trap 'rm -rf "$work_dir"' EXIT

openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -outform DER -out "$work_dir/private.der" 2>/dev/null
# openssl 버전에 따라 genpkey 의 DER 출력이 PKCS#1 일 수 있어 PKCS#8 로 맞춘다
openssl pkcs8 -topk8 -nocrypt -inform DER -in "$work_dir/private.der" -outform DER -out "$work_dir/pkcs8.der"
openssl pkey -inform DER -in "$work_dir/pkcs8.der" -pubout -outform DER -out "$work_dir/public.der"

{
    grep -vE '^JWT_(PRIVATE|PUBLIC)_KEY=' "$env_file" || true
    printf 'JWT_PRIVATE_KEY=%s\n' "$(openssl base64 -A -in "$work_dir/pkcs8.der")"
    printf 'JWT_PUBLIC_KEY=%s\n' "$(openssl base64 -A -in "$work_dir/public.der")"
} >"$work_dir/env"
# 파일을 옮기지 않고 내용만 바꿔 심볼릭 링크를 유지한다. 개인키가 들어가므로 소유자만 읽게 한다
chmod 600 "$env_file"
cat "$work_dir/env" >"$env_file"
echo "JWT 키를 만들었습니다: $env_file"
