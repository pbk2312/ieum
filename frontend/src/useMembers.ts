import { useEffect, useState } from 'react'
import { fetchMember, UNKNOWN_NICKNAME, type Member } from './api/members'

/** 아직 불러오지 못한 회원은 결과에 없다. 본인은 이미 아는 정보를 쓴다. */
export function useMembers(ids: number[], me: Member): ReadonlyMap<number, Member> {
  const [fetched, setFetched] = useState<ReadonlyMap<number, Member>>(new Map())
  const otherIds = ids.filter((id) => id !== me.id).join()

  useEffect(() => {
    if (!otherIds) return
    let active = true
    const load = async (id: number) => {
      const member = await fetchMember(id).catch(() => ({ id, nickname: UNKNOWN_NICKNAME, profileImage: null }))
      if (active) setFetched((current) => new Map(current).set(id, member))
    }
    for (const id of otherIds.split(',')) void load(Number(id))
    return () => {
      active = false
    }
  }, [otherIds])

  return new Map(fetched).set(me.id, me)
}
