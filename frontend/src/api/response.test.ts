import { expect, test } from 'vitest'
import { ApiError, errorMessage } from './response'

test('서버가 보낸 오류 문구를 그대로 쓴다', () => {
  expect(errorMessage(new ApiError('닉네임이 올바르지 않습니다.'))).toBe('닉네임이 올바르지 않습니다.')
})

test('요청이 서버에 닿지 않으면 연결 문제를 알린다', () => {
  expect(errorMessage(new TypeError('Failed to fetch'))).toBe(
    '서버에 연결하지 못했습니다. 인터넷 연결을 확인하고 다시 시도하세요.',
  )
})
