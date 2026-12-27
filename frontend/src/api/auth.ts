import { unwrap } from './response'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8081'

export const LOGIN_URL = `${API_BASE_URL}/api/auth/oauth2/naver`

// 스크립트 공격에 남지 않도록 메모리에만 둔다
let accessToken: string | null = null
let refreshing: Promise<string | null> | null = null

// 같은 Refresh Token 이 두 번 가면 로그인이 해제되므로 탭 사이에서도 순서대로 보낸다
const exclusively = <T>(task: () => Promise<T>): Promise<T> =>
  navigator.locks.request('ieum-auth', task) as Promise<T>

const postAuth = (path: 'refresh' | 'logout') =>
  fetch(`${API_BASE_URL}/api/auth/${path}`, { method: 'POST', credentials: 'include' })

/** 로그인이 만료됐으면 null 이다. */
export function refresh(): Promise<string | null> {
  refreshing ??= exclusively(async () => {
    const response = await postAuth('refresh')
    if (response.status === 401) {
      accessToken = null
    } else {
      accessToken = (await unwrap<{ accessToken: string }>(response)).accessToken
    }
    return accessToken
  }).finally(() => {
    refreshing = null
  })
  return refreshing
}

export function logout(): Promise<void> {
  return exclusively(async () => {
    const response = await postAuth('logout')
    if (!response.ok) await unwrap(response)
    accessToken = null
  })
}

export async function authFetch(path: string, init: RequestInit = {}): Promise<Response> {
  const send = (token: string | null) => {
    const headers = new Headers(init.headers)
    if (token) headers.set('Authorization', `Bearer ${token}`)
    return fetch(`${API_BASE_URL}${path}`, { ...init, headers })
  }
  const response = await send(accessToken ?? (await refresh()))
  if (response.status !== 401) return response
  const renewed = await refresh()
  return renewed ? send(renewed) : response
}
