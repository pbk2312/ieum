import type { Meetup } from './api/meetups'
import type { ScheduleCandidate, ScheduleSlot } from './api/schedule'

const WEEKDAYS = '일월화수목금토'

const seoulDate = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' })

/** 서버와 같은 기준의 오늘이다. 형식은 YYYY-MM-DD 다. */
export const seoulToday = (now = new Date()): string => seoulDate.format(now)

/** 화면에 나눠 보여 줄 날짜 조각이다. 시간을 정하지 않았으면 time 이 null 이다. */
export function slotParts({ date, startTime }: ScheduleSlot) {
  const [year, month, day] = date.split('-').map(Number)
  const weekday = WEEKDAYS[new Date(Date.UTC(year, month - 1, day)).getUTCDay()]
  if (startTime === null) return { year, month, day, weekday, time: null }
  const [hour, minute] = startTime.split(':')
  const time = `${Number(hour) < 12 ? '오전' : '오후'} ${Number(hour) % 12 || 12}:${minute}`
  return { year, month, day, weekday, time }
}

/** 올해가 아니면 연도를 붙인다. */
export function formatDate(slot: ScheduleSlot, today: string): string {
  const { year, month, day, weekday } = slotParts(slot)
  const yearText = slot.date.slice(0, 4) === today.slice(0, 4) ? '' : `${year}년 `
  return `${yearText}${month}월 ${day}일 (${weekday})`
}

export function formatSlot(slot: ScheduleSlot, today: string): string {
  const { time } = slotParts(slot)
  return time === null ? formatDate(slot, today) : `${formatDate(slot, today)} ${time}`
}

/** 약속까지 남은 날을 말한다. */
export function untilText(date: string, today: string): string {
  const days = Math.round((Date.parse(date) - Date.parse(today)) / 86_400_000)
  if (days < 0) return '지난 약속이에요'
  if (days === 0) return '오늘이에요'
  return days === 1 ? '내일이에요' : `${days}일 남았어요`
}

/** 나간 사람의 표가 남아 있을 수 있어 지금 참여자만 센다. */
export function turnout(candidates: Pick<ScheduleCandidate, 'voterIds'>[], participantIds: number[]) {
  const voters = new Set(candidates.flatMap(({ voterIds }) => voterIds))
  return {
    voted: participantIds.filter((id) => voters.has(id)),
    waiting: participantIds.filter((id) => !voters.has(id)),
  }
}

/** 지나지 않은 후보 가운데 표가 가장 많은 것들이다. 동점이면 모두 돌려준다. */
export function leaders(candidates: ScheduleCandidate[], today: string): ScheduleCandidate[] {
  const open = candidates.filter(({ date }) => !isPast(date, today))
  const most = Math.max(0, ...open.map(({ voterIds }) => voterIds.length))
  return most === 0 ? [] : open.filter(({ voterIds }) => voterIds.length === most)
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
