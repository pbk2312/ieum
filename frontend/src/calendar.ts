/** 날짜는 YYYY-MM-DD, 달은 YYYY-MM 이다. 브라우저 시간대에 밀리지 않도록 UTC 로 계산한다. */
const toUtc = (date: string) => new Date(`${date}T00:00:00Z`)
const toText = (date: Date) => date.toISOString().slice(0, 10)

export const monthOf = (date: string): string => date.slice(0, 7)

export function addDays(date: string, days: number): string {
  const moved = toUtc(date)
  moved.setUTCDate(moved.getUTCDate() + days)
  return toText(moved)
}

export function addMonths(month: string, months: number): string {
  const moved = toUtc(`${month}-01`)
  moved.setUTCMonth(moved.getUTCMonth() + months)
  return monthOf(toText(moved))
}

export function monthDays(month: string): { blanks: number; dates: string[] } {
  const first = `${month}-01`
  const last = Number(addDays(`${addMonths(month, 1)}-01`, -1).slice(8))
  return {
    blanks: toUtc(first).getUTCDay(),
    dates: Array.from({ length: last }, (_, index) => `${month}-${String(index + 1).padStart(2, '0')}`),
  }
}

export const clampDate = (date: string, min: string, max: string): string =>
  date < min ? min : date > max ? max : date
