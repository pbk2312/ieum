import { useEffect, useState } from 'react'
import { fetchMember, UNKNOWN_NICKNAME, type Member } from '../api/members'
import Avatar from './Avatar'

type Props = {
  memberId: number
  owner: boolean
  /** 로그인한 회원 본인이면 이미 아는 정보를 쓴다. */
  me: Member | null
  onRemove?: (nickname: string) => void
}

const UNKNOWN = { nickname: UNKNOWN_NICKNAME, profileImage: null }

export default function ParticipantRow({ memberId, owner, me, onRemove }: Props) {
  const [fetched, setFetched] = useState<Pick<Member, 'nickname' | 'profileImage'>>()
  const isMe = me !== null

  useEffect(() => {
    if (isMe) return
    fetchMember(memberId).then(setFetched, () => setFetched(UNKNOWN))
  }, [isMe, memberId])

  const member = me ?? fetched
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
      <span className="participant-name">{member.nickname}</span>
      {(owner || isMe) && <span className="muted">{[owner && '모임장', isMe && '나'].filter(Boolean).join(', ')}</span>}
      {onRemove && (
        <button
          type="button"
          className="button quiet small"
          aria-label={`${member.nickname} 내보내기`}
          onClick={() => onRemove(member.nickname)}
        >
          내보내기
        </button>
      )}
    </li>
  )
}
