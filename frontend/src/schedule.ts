import type { Meetup } from './api/meetups'
import type { ScheduleCandidate, ScheduleSlot } from './api/schedule'

const WEEKDAYS = '일월화수목금토'

const seoulDate = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' })

/** 서버와 같은 기준의 오늘이다. 형식은 YYYY-MM-DD 다. */
export const seoulToday = (now = new Date()): string => seoulDate.format(now)

export function formatSlot({ date, startTime }: ScheduleSlot, today: string): string {
  const [year, month, day] = date.split('-').map(Number)
  const weekday = WEEKDAYS[new Date(Date.UTC(year, month - 1, day)).getUTCDay()]
  const yearText = date.slice(0, 4) === today.slice(0, 4) ? '' : `${year}년 `
  const dateText = `${yearText}${month}월 ${day}일 (${weekday})`
  if (startTime === null) return dateText
  const [hour, minute] = startTime.split(':')
  return `${dateText} ${Number(hour) < 12 ? '오전' : '오후'} ${Number(hour) % 12 || 12}:${minute}`
}

export const meetupStatus = (
  { confirmed, candidateCount }: Pick<Meetup, 'confirmed' | 'candidateCount'>,
  today: string,
): string => {
  if (confirmed) return formatSlot(confirmed, today)
  return candidateCount === 0 ? '후보 없음' : `투표 중 · 후보 ${candidateCount}개`
}

/** 지난 날짜의 후보는 서버가 확정해 주지 않는다. */
export const isPast = (date: string, today: string): boolean => date < today

/** 후보로 올릴 수 있는 마지막 날짜다. */
export function lastDate(today: string): string {
  const rest = today.slice(4)
  return `${Number(today.slice(0, 4)) + 1}${rest === '-02-29' ? '-02-28' : rest}`
}

export function dateProblem(date: string, today: string): string | null {
  if (!date) return '날짜를 선택하세요.'
  return date < today || date > lastDate(today) ? '날짜는 오늘부터 1년 안이어야 합니다.' : null
}

/** 저장이 끝나지 않은 내 표를 미리 반영한다. */
export const withPendingVotes = (
  candidates: ScheduleCandidate[],
  pending: ReadonlyMap<number, boolean>,
  memberId: number,
): ScheduleCandidate[] =>
  candidates.map((candidate) => {
    const voted = pending.get(candidate.id)
    if (voted === undefined || voted === candidate.voterIds.includes(memberId)) return candidate
    const others = candidate.voterIds.filter((id) => id !== memberId)
    return { ...candidate, voterIds: voted ? [...others, memberId] : others }
  })
