/** 자주 틀리는 길이만 먼저 확인한다. 보이지 않는 문자는 서버가 검사한다. */
export function nicknameProblem(value: string): string | null {
  const { length } = value.trim()
  return length < 2 || length > 20 ? '닉네임은 2~20자로 입력하세요.' : null
}
