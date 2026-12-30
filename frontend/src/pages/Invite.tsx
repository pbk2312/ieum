import { useCallback, useState } from 'react'
import { fetchInvite, joinGathering } from '../api/gatherings'
import { errorMessage, isNotFound } from '../api/response'
import Link from '../components/Link'
import Pending from '../components/Pending'
import type { Notify } from '../components/Shell'
import { navigate } from '../route'
import { useLoad } from '../useLoad'

export default function Invite({ code, notify }: { code: string; notify: Notify }) {
  const { data: invite, error, reload } = useLoad(useCallback(() => fetchInvite(code), [code]))
  const [entering, setEntering] = useState(false)

  if (!invite) {
    return (
      <main className="page" tabIndex={-1}>
        {isNotFound(error) ? (
          <>
            <h1>쓸 수 없는 초대 링크입니다.</h1>
            <p className="muted">링크가 바뀌었거나 모임이 없어졌습니다. 초대한 사람에게 새 링크를 받으세요.</p>
            <Link className="button primary" href="/">
              내 모임으로
            </Link>
          </>
        ) : (
          <Pending loading="초대를 확인하는 중입니다." error={error} onRetry={reload} />
        )}
      </main>
    )
  }

  const { name, participantCount, maxParticipants, joined, gatheringId } = invite
  const full = !joined && participantCount >= maxParticipants

  const enter = async () => {
    setEntering(true)
    try {
      const { id } = await joinGathering(code)
      navigate(`/gatherings/${id}`, { replace: true })
      notify('모임에 참여했습니다.')
    } catch (reason) {
      notify(errorMessage(reason), 'error')
      await reload()
      setEntering(false)
    }
  }

  return (
    <main className="page" tabIndex={-1}>
      <h1>{name}</h1>
      <p className="muted">
        {joined
          ? '이미 함께하고 있는 모임이에요.'
          : full
            ? `정원 ${maxParticipants}명이 차서 참여할 수 없습니다.`
            : `모임에 초대받았어요. 지금 ${participantCount}명이 함께해요.`}
      </p>
      {gatheringId !== null ? (
        <Link className="button primary" href={`/gatherings/${gatheringId}`}>
          모임으로 가기
        </Link>
      ) : full ? (
        <Link className="button primary" href="/">
          내 모임으로
        </Link>
      ) : (
        <button type="button" className="button primary" disabled={entering} onClick={enter}>
          {entering ? '들어가는 중' : '참여하기'}
        </button>
      )}
    </main>
  )
}
