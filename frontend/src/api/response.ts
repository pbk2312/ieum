export class ApiError extends Error {}

/** member-service 의 공통 응답에서 data 를 꺼낸다. */
export async function unwrap<T>(response: Response): Promise<T> {
  const body = await response.json().catch(() => null)
  if (!response.ok || !body?.success) {
    throw new ApiError(body?.error?.message ?? '요청을 처리하지 못했습니다.')
  }
  return body.data as T
}

/** 화면에 보여 줄 문구. 서버가 답하지 않은 오류는 연결 문제로 안내한다. */
export const errorMessage = (reason: unknown): string =>
  reason instanceof ApiError
    ? reason.message
    : '서버에 연결하지 못했습니다. 인터넷 연결을 확인하고 다시 시도하세요.'
