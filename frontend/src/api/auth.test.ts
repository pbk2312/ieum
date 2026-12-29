import { afterEach, beforeEach, expect, test, vi } from 'vitest'

const json = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })

const token = (value: string) => json(200, { success: true, data: { accessToken: value, expiresIn: 900 }, error: null })

const unauthorized = () => json(401, { success: false, data: null, error: { code: 'UNAUTHORIZED', message: '만료' } })

const fetchMock = vi.fn<typeof fetch>()

beforeEach(() => {
  vi.resetModules()
  fetchMock.mockReset()
  vi.stubGlobal('fetch', fetchMock)
})

afterEach(() => vi.unstubAllGlobals())

const calledPaths = () => fetchMock.mock.calls.map(([url]) => new URL(String(url)).pathname)

test('동시에 재발급해도 요청은 한 번만 보낸다', async () => {
  fetchMock.mockImplementation(async () => token('a'))
  const { refresh } = await import('./auth')

  const results = await Promise.all([refresh(), refresh(), refresh()])

  expect(results).toEqual(['a', 'a', 'a'])
  expect(fetchMock).toHaveBeenCalledTimes(1)
})

test('재발급 요청은 쿠키를 함께 보낸다', async () => {
  fetchMock.mockResolvedValue(token('a'))
  const { refresh } = await import('./auth')

  await refresh()

  expect(fetchMock.mock.calls[0][1]).toMatchObject({ method: 'POST', credentials: 'include' })
})

test('다른 탭의 재발급은 앞선 요청이 끝난 뒤에 보낸다', async () => {
  let running = 0
  let maxRunning = 0
  fetchMock.mockImplementation(async () => {
    maxRunning = Math.max(maxRunning, ++running)
    await new Promise((resolve) => setTimeout(resolve, 10))
    running--
    return token('a')
  })
  const firstTab = await import('./auth')
  vi.resetModules()
  const secondTab = await import('./auth')

  await Promise.all([firstTab.refresh(), secondTab.refresh()])

  expect(fetchMock).toHaveBeenCalledTimes(2)
  expect(maxRunning).toBe(1)
})

test('로그인이 만료됐으면 재발급 결과는 null 이다', async () => {
  fetchMock.mockResolvedValue(unauthorized())
  const { refresh } = await import('./auth')

  expect(await refresh()).toBeNull()
})

test('서버 오류는 로그아웃으로 취급하지 않고 던진다', async () => {
  fetchMock.mockResolvedValue(json(500, { success: false, data: null, error: { code: 'INTERNAL', message: '오류' } }))
  const { refresh } = await import('./auth')

  await expect(refresh()).rejects.toThrow('오류')
})

test('401 을 받으면 재발급하고 한 번만 다시 시도한다', async () => {
  let issued = 0
  fetchMock.mockImplementation(async (url) =>
    String(url).endsWith('/api/auth/refresh') ? token(`t${++issued}`) : unauthorized(),
  )
  const { authFetch } = await import('./auth')

  const response = await authFetch('/api/members/me', { method: 'PATCH' })

  expect(response.status).toBe(401)
  expect(calledPaths()).toEqual(['/api/auth/refresh', '/api/members/me', '/api/auth/refresh', '/api/members/me'])
  expect(new Headers(fetchMock.mock.calls[3][1]?.headers).get('Authorization')).toBe('Bearer t2')
})

test('로그아웃하면 쿠키를 보내 폐기하고 Access Token 을 버린다', async () => {
  fetchMock.mockImplementation(async (url) =>
    String(url).endsWith('/api/auth/logout') ? new Response(null, { status: 204 }) : token('a'),
  )
  const { refresh, logout, authFetch } = await import('./auth')
  await refresh()

  await logout()
  await authFetch('/api/members/me')

  expect(fetchMock.mock.calls[1][1]).toMatchObject({ method: 'POST', credentials: 'include' })
  expect(calledPaths().slice(1, 3)).toEqual(['/api/auth/logout', '/api/auth/refresh'])
})

test('다시 로그인해야 하면 알린다', async () => {
  fetchMock.mockImplementation(async () => unauthorized())
  const { authFetch, onSessionExpired } = await import('./auth')
  const expired = vi.fn()
  const stop = onSessionExpired(expired)

  await authFetch('/api/members/me')
  expect(expired).toHaveBeenCalledTimes(1)

  stop()
  await authFetch('/api/members/me')
  expect(expired).toHaveBeenCalledTimes(1)
})

test('재발급되는데도 401 이면 로그인이 풀린 것으로 보지 않는다', async () => {
  fetchMock.mockImplementation(async (url) =>
    String(url).endsWith('/api/auth/refresh') ? token('a') : unauthorized(),
  )
  const { authFetch, onSessionExpired } = await import('./auth')
  const expired = vi.fn()
  onSessionExpired(expired)

  await authFetch('/api/members/me')

  expect(expired).not.toHaveBeenCalled()
})
