import { afterEach, beforeEach, expect, test, vi } from 'vitest'

const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status })

const token = (value: string) => json(200, { success: true, data: { accessToken: value } })

const fetchMock = vi.fn<typeof fetch>()

beforeEach(() => {
  vi.resetModules()
  fetchMock.mockReset()
  vi.stubGlobal('fetch', fetchMock)
})

afterEach(() => vi.unstubAllGlobals())

const answer = (respond: () => Response) =>
  fetchMock.mockImplementation(async (url) => (String(url).endsWith('/api/auth/refresh') ? token('a') : respond()))

const calls = () => fetchMock.mock.calls.map(([url, init]) => `${init?.method ?? 'GET'} ${url}`)

test('모임은 planning-service 에, 재발급은 member-service 에 요청한다', async () => {
  answer(() => json(200, { success: true, data: [] }))
  const { fetchMyGatherings } = await import('./gatherings')

  expect(await fetchMyGatherings()).toEqual([])
  expect(calls()).toEqual(['POST http://localhost:8081/api/auth/refresh', 'GET http://localhost:8082/api/gatherings'])
})

test('planning-service 가 401 을 주면 재발급하고 다시 요청한다', async () => {
  let attempts = 0
  answer(() =>
    ++attempts === 1
      ? json(401, { success: false, error: { message: '만료' } })
      : json(200, { success: true, data: { id: 3 } }),
  )
  const { fetchGathering } = await import('./gatherings')

  expect(await fetchGathering(3)).toEqual({ id: 3 })
  expect(attempts).toBe(2)
})

test('설명을 비우면 지우도록 빈 문자열을 보낸다', async () => {
  answer(() => json(200, { success: true, data: { id: 3 } }))
  const { changeGathering } = await import('./gatherings')

  await changeGathering(3, { name: '소풍', description: '' })

  expect(fetchMock.mock.calls[1][1]).toMatchObject({ method: 'PATCH', body: '{"name":"소풍","description":""}' })
})

test('본문이 없는 요청의 주소와 메서드', async () => {
  answer(() => new Response(null, { status: 204 }))
  const { deleteGathering, leaveGathering, removeParticipant } = await import('./gatherings')

  await deleteGathering(3)
  await leaveGathering(3)
  await removeParticipant(3, 9)

  expect(calls().slice(1)).toEqual([
    'DELETE http://localhost:8082/api/gatherings/3',
    'DELETE http://localhost:8082/api/gatherings/3/participants/me',
    'DELETE http://localhost:8082/api/gatherings/3/participants/9',
  ])
})

test('만들기, 재발급, 미리보기, 참여의 주소와 메서드', async () => {
  answer(() => json(200, { success: true, data: { inviteCode: 'new' } }))
  const { createGathering, fetchInvite, joinGathering, reissueInviteCode } = await import('./gatherings')

  await createGathering({ name: '소풍', description: '' })
  expect(await reissueInviteCode(3)).toBe('new')
  await fetchInvite('code')
  await joinGathering('code')

  expect(calls().slice(1)).toEqual([
    'POST http://localhost:8082/api/gatherings',
    'POST http://localhost:8082/api/gatherings/3/invite-code',
    'GET http://localhost:8082/api/gathering-invites/code',
    'POST http://localhost:8082/api/gathering-invites/code/join',
  ])
})
