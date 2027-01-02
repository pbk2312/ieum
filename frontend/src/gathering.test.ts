import { expect, test } from 'vitest'
import { descriptionProblem, nameProblem } from './gathering'

test.each(['가나', ' 가나 ', '가'.repeat(30)])('이름 "%s" 는 쓸 수 있다', (name) => {
  expect(nameProblem(name)).toBeNull()
})

test.each(['', ' 가 ', '가'.repeat(31)])('이름 "%s" 는 쓸 수 없다', (name) => {
  expect(nameProblem(name)).toBe('모임 이름은 2~30자로 입력하세요.')
})

test('약속 이름의 오류에는 약속이라고 쓴다', () => {
  expect(nameProblem('가', '약속')).toBe('약속 이름은 2~30자로 입력하세요.')
})

test('설명은 비우거나 500자까지 쓸 수 있다', () => {
  expect(descriptionProblem('')).toBeNull()
  expect(descriptionProblem(` ${'가'.repeat(500)} `)).toBeNull()
  expect(descriptionProblem('가'.repeat(501))).toBe('설명은 500자 이하로 입력하세요.')
})
