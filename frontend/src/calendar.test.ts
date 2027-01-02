import { expect, test } from 'vitest'
import { addDays, addMonths, clampDate, monthDays, monthOf } from './calendar'

test('1일의 요일만큼 앞을 비운다', () => {
  const { blanks, dates } = monthDays('2027-01')
  expect(blanks).toBe(5)
  expect(dates[0]).toBe('2027-01-01')
  expect(dates.at(-1)).toBe('2027-01-31')
})

test('윤년 2월은 29일까지다', () => {
  expect(monthDays('2028-02').dates).toHaveLength(29)
})

test('달과 해를 넘긴다', () => {
  expect(addDays('2027-01-01', -1)).toBe('2026-12-31')
  expect(addDays('2027-02-28', 1)).toBe('2027-03-01')
  expect(addMonths('2027-12', 1)).toBe('2028-01')
  expect(addMonths('2027-01', -1)).toBe('2026-12')
})

test('고를 수 있는 범위 안으로 맞춘다', () => {
  expect(clampDate('2026-12-31', '2027-01-02', '2028-01-02')).toBe('2027-01-02')
  expect(clampDate('2028-02-01', '2027-01-02', '2028-01-02')).toBe('2028-01-02')
  expect(clampDate('2027-05-05', '2027-01-02', '2028-01-02')).toBe('2027-05-05')
})

test('날짜에서 달을 꺼낸다', () => {
  expect(monthOf('2027-01-09')).toBe('2027-01')
})
