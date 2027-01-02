import { useEffect, useRef, useState, type KeyboardEvent } from 'react'
import { addDays, addMonths, clampDate, monthDays, monthOf } from '../calendar'
import { formatDate } from '../schedule'
import Icon from './Icon'

type Props = {
  value: string
  today: string
  max: string
  /** 이미 후보로 올라온 날짜다. */
  marked: string[]
  labelledBy: string
  describedBy: string
  onChange: (date: string) => void
}

const STEPS: Record<string, number> = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7 }
const WEEKDAYS = '일월화수목금토'

export default function Calendar({ value, today, max, marked, labelledBy, describedBy, onChange }: Props) {
  // 방향키로 옮기는 자리다. 탭은 이 날짜 하나에만 멈춘다
  const [cursor, setCursor] = useState(value || today)
  const grid = useRef<HTMLDivElement>(null)
  const moved = useRef(false)
  const month = monthOf(cursor)
  const { blanks, dates } = monthDays(month)

  useEffect(() => {
    if (!moved.current) return
    moved.current = false
    grid.current?.querySelector<HTMLElement>('[tabindex="0"]')?.focus()
  }, [cursor])

  const turn = (months: number) => setCursor(clampDate(`${addMonths(month, months)}-01`, today, max))

  const move = (event: KeyboardEvent) => {
    const step = STEPS[event.key]
    if (step === undefined) return
    event.preventDefault()
    moved.current = true
    setCursor(clampDate(addDays(cursor, step), today, max))
  }

  return (
    <div className="calendar" role="group" aria-labelledby={labelledBy} aria-describedby={describedBy}>
      <div className="calendar-head">
        <button
          type="button"
          className="icon-button"
          aria-label="이전 달"
          disabled={month === monthOf(today)}
          onClick={() => turn(-1)}
        >
          <Icon name="left" />
        </button>
        <strong aria-live="polite">
          {month.slice(0, 4)}년 {Number(month.slice(5))}월
        </strong>
        <button
          type="button"
          className="icon-button"
          aria-label="다음 달"
          disabled={month === monthOf(max)}
          onClick={() => turn(1)}
        >
          <Icon name="right" />
        </button>
      </div>
      <div className="calendar-week" aria-hidden="true">
        {Array.from(WEEKDAYS, (weekday) => (
          <span key={weekday}>{weekday}</span>
        ))}
      </div>
      <div ref={grid} className="calendar-days" onKeyDown={move}>
        {dates.map((date, index) => {
          const isMarked = marked.includes(date)
          return (
            <button
              key={date}
              type="button"
              style={index === 0 ? { gridColumnStart: blanks + 1 } : undefined}
              tabIndex={date === cursor ? 0 : -1}
              disabled={date < today || date > max}
              aria-pressed={date === value}
              aria-current={date === today ? 'date' : undefined}
              aria-label={`${formatDate({ date, startTime: null }, today)}${isMarked ? ', 이미 올린 날짜' : ''}`}
              data-marked={isMarked || undefined}
              onClick={() => {
                setCursor(date)
                onChange(date)
              }}
            >
              {index + 1}
            </button>
          )
        })}
      </div>
    </div>
  )
}
