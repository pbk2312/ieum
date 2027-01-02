import type { Member } from '../api/members'
import type { ScheduleCandidate } from '../api/schedule'
import { formatDate, formatSlot, isPast, slotParts } from '../schedule'
import Badge from './Badge'
import DateTile from './DateTile'
import Menu from './Menu'
import VoterNames from './VoterNames'

type Props = {
  candidate: ScheduleCandidate
  member: Member
  today: string
  participantCount: number
  leading: boolean
  pending: boolean
  onToggle: (voted: boolean) => void
  /** 권한이 있을 때만 넣는다. */
  onConfirm?: () => void
  onRemove?: () => void
}

export default function CandidateRow({
  candidate,
  member,
  today,
  participantCount,
  leading,
  pending,
  onToggle,
  onConfirm,
  onRemove,
}: Props) {
  const { voterIds } = candidate
  const past = isPast(candidate.date, today)
  const slot = formatSlot(candidate, today)
  const { time } = slotParts(candidate)

  return (
    <li className={past ? 'candidate past' : 'candidate'}>
      <label>
        <DateTile slot={candidate} tone={past ? 'past' : 'plain'} />
        <span className="candidate-slot">
          <span className="candidate-date">{formatDate(candidate, today)}</span>
          <span className="candidate-time">
            <span className="muted">{time ?? '시간 미정'}</span>
            {leading && <Badge tone="lead">가장 많아요</Badge>}
            {past && <Badge tone="warning">지난 날짜</Badge>}
          </span>
        </span>
        <span className="candidate-count">{voterIds.length}명</span>
        <input
          type="checkbox"
          checked={voterIds.includes(member.id)}
          aria-disabled={pending}
          onChange={(event) => onToggle(event.target.checked)}
        />
      </label>
      <span className="tally" aria-hidden="true">
        <span style={{ transform: `scaleX(${Math.min(1, voterIds.length / participantCount)})` }} />
      </span>
      <div className="candidate-foot">
        <VoterNames voterIds={voterIds} me={member} />
        {(onConfirm || onRemove) && (
          <div className="candidate-actions">
            {onConfirm && (
              <button type="button" className="button secondary small" aria-label={`${slot} 확정`} onClick={onConfirm}>
                확정
              </button>
            )}
            {onRemove && (
              <Menu
                label={`${slot} 관리`}
                items={[{ label: '후보 삭제', icon: 'trash', danger: true, run: onRemove }]}
              />
            )}
          </div>
        )}
      </div>
    </li>
  )
}
