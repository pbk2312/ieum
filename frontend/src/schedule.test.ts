import { expect, test } from 'vitest'
import { dateProblem, formatSlot, isPast, lastDate, meetupStatus, seoulToday, withPendingVotes } from './schedule'

test.each([
  ['19:00', '1월 16일 (토) 오후 7:00'],
  ['09:05', '1월 16일 (토) 오전 9:05'],
  ['12:00', '1월 16일 (토) 오후 12:00'],
  ['00:30', '1월 16일 (토) 오전 12:30'],
  [null, '1월 16일 (토)'],
])('시작 시간 %s 의 표시', (startTime, expected) => {
  expect(formatSlot({ date: '2027-01-16', startTime }, '2027-01-02')).toBe(expected)
})

test('올해가 아니면 연도를 붙인다', () => {
  expect(formatSlot({ date: '2028-01-01', startTime: null }, '2027-01-02')).toBe('2028년 1월 1일 (토)')
})

test('오늘은 한국 시간으로 판단한다', () => {
  expect(seoulToday(new Date('2027-01-01T14:59:59Z'))).toBe('2027-01-01')
  expect(seoulToday(new Date('2027-01-01T15:00:00Z'))).toBe('2027-01-02')
})

test('1년 뒤에 같은 날이 없으면 그달의 마지막 날이다', () => {
  expect(lastDate('2027-01-02')).toBe('2028-01-02')
  expect(lastDate('2028-02-29')).toBe('2029-02-28')
})

test.each(['2027-01-02', '2028-01-02'])('날짜 %s 는 올릴 수 있다', (date) => {
  expect(dateProblem(date, '2027-01-02')).toBeNull()
})

test.each(['2027-01-01', '2028-01-03', '12027-01-02'])('날짜 %s 는 올릴 수 없다', (date) => {
  expect(dateProblem(date, '2027-01-02')).toBe('날짜는 오늘부터 1년 안이어야 합니다.')
})

test('날짜를 비우면 올릴 수 없다', () => {
  expect(dateProblem('', '2027-01-02')).toBe('날짜를 선택하세요.')
})

test('어제까지가 지난 날짜다', () => {
  expect(isPast('2027-01-01', '2027-01-02')).toBe(true)
  expect(isPast('2027-01-02', '2027-01-02')).toBe(false)
})

test.each([
  [null, 0, '후보 없음'],
  [null, 3, '투표 중 · 후보 3개'],
  [{ date: '2027-01-16', startTime: '19:00' }, 3, '1월 16일 (토) 오후 7:00'],
])('약속 목록의 상태 표시 %#', (confirmed, candidateCount, expected) => {
  expect(meetupStatus({ confirmed, candidateCount }, '2027-01-02')).toBe(expected)
})

test('저장 중인 내 표만 미리 반영한다', () => {
  const candidate = (id: number, voterIds: number[]) => ({ id, date: '2027-01-16', startTime: null, proposerId: 1, voterIds })
  const candidates = [candidate(1, [7]), candidate(2, [7, 9]), candidate(3, [9]), candidate(4, [7, 9])]
  const pending = new Map([
    [1, true],
    [2, false],
    [3, true],
  ])

  expect(withPendingVotes(candidates, pending, 9).map(({ voterIds }) => voterIds)).toEqual([[7, 9], [7], [9], [7, 9]])
})
