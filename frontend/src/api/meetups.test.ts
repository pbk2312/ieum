import { afterEach, beforeEach, expect, test, vi } from 'vitest'

const json = (body: unknown) => new Response(JSON.stringify(body), { status: 200 })

const meetup = { id: 7, name: '신년회', creatorId: 1, confirmed: null, candidateCount: 0 }

const fetchMock = vi.fn<typeof fetch>()

beforeEach(() => {
  vi.resetModules()
  fetchMock.mockReset()
  fetchMock.mockImplementation(async (url, init) => {
    if (String(url).endsWith('/api/auth/refresh')) return json({ success: true, data: { accessToken: 'a' } })
    if (init?.method === 'DELETE') return new Response(null, { status: 204 })
    return json({ success: true, data: init?.method === 'GET' ? [meetup] : meetup })
  })
  vi.stubGlobal('fetch', fetchMock)
})

afterEach(() => vi.unstubAllGlobals())

const BASE = 'http://localhost:8082/api/gatherings/3/meetups'

test('약속 요청의 주소, 메서드, 본문', async () => {
  const api = await import('./meetups')

  expect(await api.fetchMeetups(3)).toEqual([meetup])
  expect(await api.createMeetup(3, '신년회')).toEqual(meetup)
  expect(await api.renameMeetup(3, 7, '신년회')).toEqual(meetup)
  await api.deleteMeetup(3, 7)

  expect(fetchMock.mock.calls.slice(1).map(([url, init]) => [init?.method, url, init?.body])).toEqual([
    ['GET', BASE, undefined],
    ['POST', BASE, '{"name":"신년회"}'],
    ['PATCH', `${BASE}/7`, '{"name":"신년회"}'],
    ['DELETE', `${BASE}/7`, undefined],
  ])
})
