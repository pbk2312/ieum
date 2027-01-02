import type { ScheduleSlot } from '../api/schedule'
import { slotParts } from '../schedule'
import Icon from './Icon'

type Props = {
  /** 없으면 정하지 않은 날짜로 그린다. */
  slot: ScheduleSlot | null
  tone?: 'plain' | 'confirmed' | 'past'
}

/** 꾸미는 요소다. 날짜는 옆에 글로 함께 써야 한다. */
export default function DateTile({ slot, tone = 'plain' }: Props) {
  if (!slot) {
    return (
      <span className="date-tile open" aria-hidden="true">
        <Icon name="calendar" size={22} />
      </span>
    )
  }
  const { month, day, weekday } = slotParts(slot)
  return (
    <span className={`date-tile ${tone}`} aria-hidden="true">
      <span>{month}월</span>
      <strong>{day}</strong>
      <span>{weekday}</span>
    </span>
  )
}
