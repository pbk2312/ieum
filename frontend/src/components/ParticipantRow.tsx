import type { Member } from '../api/members'
import Avatar from './Avatar'
import Badge from './Badge'
import Menu from './Menu'

type Props = {
  /** 불러오는 중이면 undefined 다. */
  member: Member | undefined
  owner: boolean
  isMe: boolean
  onRemove?: (nickname: string) => void
}

export default function ParticipantRow({ member, owner, isMe, onRemove }: Props) {
  if (!member) {
    return (
      <li className="participant">
        <span className="avatar" />
        <span className="muted">불러오는 중</span>
      </li>
    )
  }
  return (
    <li className="participant">
      <Avatar member={member} />
      <span className="participant-name">
        {member.nickname}
        {isMe && <span className="muted"> (나)</span>}
      </span>
      {owner && <Badge>모임장</Badge>}
      {onRemove && (
        <Menu
          label={`${member.nickname} 관리`}
          items={[{ label: '내보내기', icon: 'out', danger: true, run: () => onRemove(member.nickname) }]}
        />
      )}
    </li>
  )
}
