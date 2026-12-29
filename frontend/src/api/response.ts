export class ApiError extends Error {
  readonly status: number

  constructor(message: string, status: number) {
    super(message)
    this.status = status
  }
}

const toError = (body: { error?: { message?: string } } | null, status: number) =>
  new ApiError(body?.error?.message ?? '요청을 처리하지 못했습니다.', status)

/** 두 서비스의 공통 응답에서 data 를 꺼낸다. */
export async function unwrap<T>(response: Response): Promise<T> {
  const body = await response.json().catch(() => null)
  if (!response.ok || !body?.success) throw toError(body, response.status)
  return body.data as T
}

/** 성공하면 본문이 없는 응답에 쓴다. */
export async function expectOk(response: Response): Promise<void> {
  if (!response.ok) throw toError(await response.json().catch(() => null), response.status)
}

/** 화면에 보여 줄 문구. 서버가 답하지 않은 오류는 연결 문제로 안내한다. */
export const errorMessage = (reason: unknown): string =>
  reason instanceof ApiError
    ? reason.message
    : '서버에 연결하지 못했습니다. 인터넷 연결을 확인하고 다시 시도하세요.'

export const isNotFound = (reason: unknown): boolean => reason instanceof ApiError && reason.status === 404
