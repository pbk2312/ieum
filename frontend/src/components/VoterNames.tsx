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
      return [id, nickname] as const
    }
    void Promise.all(otherIds.split(',').map(Number).map(load)).then((entries) => {
      if (active) setFetched(new Map(entries))
    })
    return () => {
      active = false
    }
  }, [otherIds])

  if (voterIds.length === 0) return null

  const names = voterIds.map((id) => (id === me.id ? me.nickname : fetched.get(id)))
  if (names.includes(undefined)) return <p className="voters">투표한 사람을 불러오는 중</p>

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
