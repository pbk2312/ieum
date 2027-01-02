import type { Member } from '../api/members'
import Avatar from './Avatar'

type Props = {
  /** 아직 불러오지 못한 회원은 undefined 다. */
  members: (Member | undefined)[]
  max?: number
}

/** 꾸미는 요소다. 이름이나 인원은 옆에 글로 함께 써야 한다. */
export default function AvatarStack({ members, max = 5 }: Props) {
  const shown = members.length > max ? members.slice(0, max - 1) : members
  const rest = members.length - shown.length
  return (
    <span className="avatar-stack" aria-hidden="true">
      {shown.map((member, index) =>
        member ? <Avatar key={member.id} member={member} /> : <span key={`blank-${index}`} className="avatar" />,
      )}
      {rest > 0 && <span className="avatar avatar-rest">+{rest}</span>}
    </span>
  )
}
