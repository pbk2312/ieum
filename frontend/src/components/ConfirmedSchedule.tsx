import type { Member } from '../api/members'
import type { ScheduleCandidate } from '../api/schedule'
import { isPast, slotParts, untilText } from '../schedule'
import VoterNames from './VoterNames'

type Props = {
  candidate: ScheduleCandidate
  member: Member
  today: string
  /** 권한이 있을 때만 넣는다. */
  onCancel?: () => void
}

export default function ConfirmedSchedule({ candidate, member, today, onCancel }: Props) {
  const { year, month, day, weekday, time } = slotParts(candidate)
  const past = isPast(candidate.date, today)

  return (
    <div className={past ? 'decision past' : 'decision'}>
      <p className="decision-until">{untilText(candidate.date, today)}</p>
      <p className="decision-date">
        {candidate.date.slice(0, 4) !== today.slice(0, 4) && `${year}년 `}
        {month}월 {day}일 {weekday}요일
      </p>
      <p className="decision-time">
        {time ?? '시간은 아직 정하지 않았어요.'}
        {time && !past && '에 만나요.'}
      </p>
      <div className="decision-foot">
        <div>
          <p className="decision-label">이날 된다고 한 사람 {candidate.voterIds.length}명</p>
          {candidate.voterIds.length > 0 && <VoterNames voterIds={candidate.voterIds} me={member} />}
        </div>
        {onCancel && (
          <button type="button" className="button secondary small" onClick={onCancel}>
            확정 취소
          </button>
        )}
      </div>
    </div>
  )
}
