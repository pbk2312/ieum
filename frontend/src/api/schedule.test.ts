import { afterEach, beforeEach, expect, test, vi } from 'vitest'

const json = (body: unknown) => new Response(JSON.stringify(body), { status: 200 })

const schedule = { confirmedCandidateId: null, candidates: [] }

const fetchMock = vi.fn<typeof fetch>()

beforeEach(() => {
  vi.resetModules()
  fetchMock.mockReset()
  fetchMock.mockImplementation(async (url) =>
    json({ success: true, data: String(url).endsWith('/api/auth/refresh') ? { accessToken: 'a' } : schedule }),
  )
  vi.stubGlobal('fetch', fetchMock)
})

afterEach(() => vi.unstubAllGlobals())

const BASE = 'http://localhost:8082/api/gatherings/3/meetups/7/schedule'

test('일정 요청의 주소, 메서드, 본문', async () => {
  const api = await import('./schedule')

  expect(await api.fetchSchedule(3, 7)).toEqual(schedule)
  await api.proposeCandidate(3, 7, { date: '2027-01-16', startTime: '19:00' })
  await api.proposeCandidate(3, 7, { date: '2027-01-17', startTime: null })
  await api.removeCandidate(3, 7, 5)
  await api.changeVote(3, 7, 5, true)
  await api.changeVote(3, 7, 5, false)
  await api.confirmSchedule(3, 7, 5)
  await api.cancelConfirmation(3, 7)

  expect(fetchMock.mock.calls.slice(1).map(([url, init]) => [init?.method, url, init?.body])).toEqual([
    ['GET', BASE, undefined],
    ['POST', `${BASE}/candidates`, '{"date":"2027-01-16","startTime":"19:00"}'],
    ['POST', `${BASE}/candidates`, '{"date":"2027-01-17","startTime":null}'],
    ['DELETE', `${BASE}/candidates/5`, undefined],
    ['PUT', `${BASE}/candidates/5/votes/me`, undefined],
    ['DELETE', `${BASE}/candidates/5/votes/me`, undefined],
    ['PUT', `${BASE}/confirmation`, '{"candidateId":5}'],
    ['DELETE', `${BASE}/confirmation`, undefined],
  ])
})
