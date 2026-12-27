import { expect, test } from 'vitest'
import { nicknameProblem } from './nickname'

test.each(['가나', '가'.repeat(20), ' 이음 '])('"%s" 는 쓸 수 있다', (value) => {
  expect(nicknameProblem(value)).toBeNull()
})

test.each(['', '가', ' 가 ', '가'.repeat(21)])('"%s" 는 길이가 맞지 않는다', (value) => {
  expect(nicknameProblem(value)).toBe('닉네임은 2~20자로 입력하세요.')
})
