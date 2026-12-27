import { expect, test } from 'vitest'
import { loginErrorMessage } from './loginError'

test.each([
  ['cancelled', '로그인을 취소했습니다.'],
  ['invalid_state', '로그인 시간이 지났습니다. 다시 로그인하세요.'],
  ['login_failed', '로그인하지 못했습니다. 다시 시도하세요.'],
  ['unknown', '로그인하지 못했습니다. 다시 시도하세요.'],
])('error=%s 이면 안내 문구를 보여 준다', (code, message) => {
  expect(loginErrorMessage(code)).toBe(message)
})

test('error 가 없으면 안내 문구도 없다', () => {
  expect(loginErrorMessage(null)).toBeNull()
})
