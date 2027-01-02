import { useEffect, useState } from 'react'
import { fetchMember, UNKNOWN_NICKNAME, type Member } from '../api/members'

type Props = { voterIds: number[]; me: Member }

const SHOWN = 2

export default function VoterNames({ voterIds, me }: Props) {
  const [fetched, setFetched] = useState<ReadonlyMap<number, string>>(new Map())
  const otherIds = voterIds.filter((id) => id !== me.id).join()

  useEffect(() => {
    if (!otherIds) return
    let active = true
    const load = async (id: number) => {
      const nickname = await fetchMember(id).then(
        (member) => member.nickname,
        () => UNKNOWN_NICKNAME,
      )
      if (active) setFetched((current) => new Map(current).set(id, nickname))
    }
    for (const id of otherIds.split(',')) void load(Number(id))
    return () => {
      active = false
    }
  }, [otherIds])

  if (voterIds.length === 0) return null

  const known = voterIds.map((id) => (id === me.id ? me.nickname : fetched.get(id)))
  if (known.every((name) => name === undefined)) return <p className="voters">투표한 사람을 불러오는 중</p>

  const names = known.map((name) => name ?? '불러오는 중')
  const first = names.slice(0, SHOWN).join(', ')
  if (names.length <= SHOWN) return <p className="voters">{first}</p>
  return (
    <details className="voters">
      <summary>
        {first} 외 {names.length - SHOWN}명
      </summary>
      <p>{names.slice(SHOWN).join(', ')}</p>
    </details>
  )
}
