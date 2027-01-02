import type { Member } from '../api/members'
import { useMembers } from '../useMembers'
import AvatarStack from './AvatarStack'

type Props = { voterIds: number[]; me: Member }

const SHOWN = 2

export default function VoterNames({ voterIds, me }: Props) {
  const members = useMembers(voterIds, me)

  if (voterIds.length === 0) return <p className="voters">아직 고른 사람이 없어요.</p>

  const voters = voterIds.map((id) => members.get(id))
  const names = voters.map((voter) => voter?.nickname ?? '불러오는 중')
  const first = names.slice(0, SHOWN).join(', ')
  if (names.length <= SHOWN) {
    return (
      <p className="voters">
        <AvatarStack members={voters} />
        {first}
      </p>
    )
  }
  return (
    <details className="voters">
      <summary>
        <AvatarStack members={voters} />
        <span className="voters-text">
          {first} 외 {names.length - SHOWN}명
        </span>
      </summary>
      <p>{names.join(', ')}</p>
    </details>
  )
}
