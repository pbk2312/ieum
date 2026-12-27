const MESSAGES: Record<string, string> = {
  cancelled: '로그인을 취소했습니다.',
  invalid_state: '로그인 시간이 지났습니다. 다시 로그인하세요.',
}

export function loginErrorMessage(code: string | null): string | null {
  if (code === null) return null
  return MESSAGES[code] ?? '로그인하지 못했습니다. 다시 시도하세요.'
}
