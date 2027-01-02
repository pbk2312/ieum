import { expect, test } from 'vitest'
import { ApiError, errorMessage, expectOk, unwrap } from './response'

test('서버가 보낸 오류 문구를 그대로 쓴다', () => {
  expect(errorMessage(new ApiError('닉네임이 올바르지 않습니다.', 400))).toBe('닉네임이 올바르지 않습니다.')
})

test('요청이 서버에 닿지 않으면 연결 문제를 알린다', () => {
  expect(errorMessage(new TypeError('Failed to fetch'))).toBe(
    '서버에 연결하지 못했습니다. 인터넷 연결을 확인하고 다시 시도하세요.',
  )
})

test('본문이 없는 204 는 성공이다', async () => {
  await expect(expectOk(new Response(null, { status: 204 }))).resolves.toBeUndefined()
})

test.each([
  ['unwrap', unwrap],
  ['expectOk', expectOk],
])('%s 는 실패의 상태 코드와 문구를 함께 던진다', async (_, read) => {
  const response = new Response('{"success":false,"error":{"message":"모임을 찾을 수 없습니다."}}', { status: 404 })

  await expect(read(response)).rejects.toMatchObject({ status: 404, message: '모임을 찾을 수 없습니다.' })
})
