import { API_BASE_URL, authFetch, refresh } from './auth'
import { unwrap } from './response'

export type Member = {
  id: number
  nickname: string
  profileImage: string | null
}

/** 탈퇴했거나 조회에 실패한 회원의 자리에 쓴다. */
export const UNKNOWN_NICKNAME = '알 수 없는 회원'

// 서명 검증은 서버가 하므로 여기서는 조회할 ID 만 읽는다
const subject = (token: string): string =>
  JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))).sub

const members = new Map<number, Promise<Member>>()

/** 참여자마다 부르므로 한 번 조회한 회원은 새로고침할 때까지 다시 묻지 않는다. */
export function fetchMember(id: number): Promise<Member> {
  const known = members.get(id)
  if (known) return known
  const request = fetch(`${API_BASE_URL}/api/members/${id}`).then(unwrap<Member>)
  members.set(id, request)
  request.catch(() => members.delete(id))
  return request
}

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
  const member = await unwrap<Member>(response)
  members.set(member.id, Promise.resolve(member))
  return member
}
