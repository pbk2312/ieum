import type { Participant } from '../api/gatherings'
import type { Member } from '../api/members'
import { useMembers } from '../useMembers'
import ParticipantRow from './ParticipantRow'

type Props = {
  participants: Participant[]
  maxParticipants: number
  me: Member
  /** 내보낼 권한이 있을 때만 넣는다. */
  onRemove?: (memberId: number, nickname: string) => void
}

export default function ParticipantSection({ participants, maxParticipants, me, onRemove }: Props) {
  const members = useMembers(
    participants.map(({ memberId }) => memberId),
    me,
  )
  return (
    <section aria-labelledby="participants-title">
      <div className="heading">
        <h2 id="participants-title">참여자</h2>
        <span className="muted">
          {participants.length} / {maxParticipants}명
        </span>
      </div>
      <ul className="participants">
        {participants.map(({ memberId, owner }) => (
          <ParticipantRow
            key={memberId}
            member={members.get(memberId)}
            owner={owner}
            isMe={memberId === me.id}
            onRemove={onRemove && !owner ? (nickname) => onRemove(memberId, nickname) : undefined}
          />
        ))}
      </ul>
    </section>
  )
}
