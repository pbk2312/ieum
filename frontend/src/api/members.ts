import { authFetch, refresh } from './auth'
import { unwrap } from './response'

export type Member = {
  id: number
  nickname: string
  profileImage: string | null
}

// 서명 검증은 서버가 하므로 여기서는 조회할 ID 만 읽는다
const subject = (token: string): string =>
  JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))).sub

/** 로그인하지 않았으면 null 이다. */
export async function fetchMe(): Promise<Member | null> {
  const token = await refresh()
  if (!token) return null
  return unwrap<Member>(await authFetch(`/api/members/${subject(token)}`))
}

export async function changeNickname(nickname: string): Promise<Member> {
  const response = await authFetch('/api/members/me', {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ nickname }),
  })
  return unwrap<Member>(response)
}
