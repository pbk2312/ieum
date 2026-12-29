import { afterEach, beforeEach, expect, test, vi } from 'vitest'

const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status })

const jwt = (sub: string) => `header.${btoa(JSON.stringify({ sub }))}.signature`

const member = { id: 7, nickname: '이음', profileImage: null }

const fetchMock = vi.fn<typeof fetch>()

beforeEach(() => {
  vi.resetModules()
  fetchMock.mockReset()
  vi.stubGlobal('fetch', fetchMock)
})

afterEach(() => vi.unstubAllGlobals())

const refreshed = () => json(200, { success: true, data: { accessToken: jwt('7') }, error: null })

test('토큰의 sub 로 내 정보를 조회한다', async () => {
  fetchMock.mockResolvedValueOnce(refreshed()).mockResolvedValueOnce(json(200, { success: true, data: member }))
  const { fetchMe } = await import('./members')

  expect(await fetchMe()).toEqual(member)
  expect(String(fetchMock.mock.calls[1][0])).toMatch(/\/api\/members\/7$/)
})

test('로그인하지 않았으면 내 정보는 null 이다', async () => {
  fetchMock.mockResolvedValue(json(401, { success: false, error: { message: '만료' } }))
  const { fetchMe } = await import('./members')

  expect(await fetchMe()).toBeNull()
})

test('닉네임 변경이 거절되면 서버 메시지를 던진다', async () => {
  fetchMock
    .mockResolvedValueOnce(refreshed())
    .mockResolvedValueOnce(json(400, { success: false, error: { message: '닉네임은 2자 이상' } }))
  const { changeNickname } = await import('./members')

  await expect(changeNickname('a')).rejects.toThrow('닉네임은 2자 이상')
  expect(fetchMock.mock.calls[1][1]).toMatchObject({ method: 'PATCH', body: '{"nickname":"a"}' })
})

test('같은 회원은 한 번만 조회한다', async () => {
  fetchMock.mockImplementation(async () => json(200, { success: true, data: member }))
  const { fetchMember } = await import('./members')

  expect(await Promise.all([fetchMember(7), fetchMember(7)])).toEqual([member, member])
  expect(fetchMock).toHaveBeenCalledTimes(1)
})

test('조회에 실패한 회원은 다시 조회한다', async () => {
  fetchMock
    .mockResolvedValueOnce(json(500, { success: false, error: { message: '오류' } }))
    .mockResolvedValueOnce(json(200, { success: true, data: member }))
  const { fetchMember } = await import('./members')

  await expect(fetchMember(7)).rejects.toThrow('오류')
  expect(await fetchMember(7)).toEqual(member)
})

test('닉네임을 바꾸면 조회 결과도 바뀐다', async () => {
  const renamed = { ...member, nickname: '새이름' }
  fetchMock
    .mockResolvedValueOnce(json(200, { success: true, data: member }))
    .mockResolvedValueOnce(refreshed())
    .mockResolvedValueOnce(json(200, { success: true, data: renamed }))
  const { changeNickname, fetchMember } = await import('./members')
  await fetchMember(7)

  await changeNickname('새이름')

  expect(await fetchMember(7)).toEqual(renamed)
})
