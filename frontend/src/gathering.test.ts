import { expect, test } from 'vitest'
import { descriptionProblem, isOwnedBy, meetupActions, nameProblem } from './gathering'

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

test('모임장만 모임의 주인이다', () => {
  const participants = [
    { memberId: 1, owner: true },
    { memberId: 2, owner: false },
  ]

  expect([1, 2, 3].map((memberId) => isOwnedBy({ participants }, memberId))).toEqual([true, false, false])
})

const voting = { confirmedCandidateId: null }
const confirmed = { confirmedCandidateId: 5 }

test.each([
  ['모임장', true, 1, voting, { rename: true, remove: true }],
  ['만든 사람', false, 2, voting, { rename: true, remove: true }],
  ['그 밖의 참여자', false, 3, voting, { rename: false, remove: false }],
  ['확정된 약속의 모임장', true, 1, confirmed, { rename: true, remove: false }],
  ['일정을 아직 모르는 모임장', true, 1, undefined, { rename: true, remove: false }],
])('%s 의 약속 버튼', (_, isOwner, memberId, schedule, expected) => {
  expect(meetupActions({ creatorId: 2 }, { isOwner, memberId }, schedule)).toEqual(expected)
})
