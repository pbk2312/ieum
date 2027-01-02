import { useCallback, useState } from 'react'
import { fetchInvite, joinGathering } from '../api/gatherings'
import { errorMessage, isNotFound } from '../api/response'
import Link from '../components/Link'
import Missing from '../components/Missing'
import Pending from '../components/Pending'
import Photo from '../components/Photo'
import type { Notify } from '../components/Shell'
import { navigate } from '../route'
import { useLoad } from '../useLoad'

export default function Invite({ code, notify }: { code: string; notify: Notify }) {
  const { data: invite, error, reload } = useLoad(useCallback(() => fetchInvite(code), [code]))
  const [entering, setEntering] = useState(false)

  if (!invite) {
    return isNotFound(error) ? (
      <Missing
        title="쓸 수 없는 초대 링크입니다."
        message="링크가 바뀌었거나 모임이 없어졌습니다. 초대한 사람에게 새 링크를 받으세요."
        href="/"
        action="내 모임으로"
      />
    ) : (
      <main className="page" tabIndex={-1}>
        <Pending titled loading="초대를 확인하는 중입니다." error={error} onRetry={reload} />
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
    <main className="split" tabIndex={-1}>
      <div className="split-text">
        <h1>
          <span className="invite-name">{name}</span>
          {joined ? '이미 함께하고 있어요' : full ? '정원이 모두 찼어요' : '초대장이 도착했어요'}
        </h1>
        <p className="lead">
          {joined
            ? `${participantCount}명이 함께하는 모임이에요.`
            : full
              ? `정원 ${maxParticipants}명이 차서 지금은 참여할 수 없습니다.`
              : `지금 ${participantCount}명이 함께하고 있어요. 참여하면 되는 날을 골라 투표할 수 있어요.`}
        </p>
        {gatheringId !== null ? (
          <Link className="button primary large" href={`/gatherings/${gatheringId}`}>
            모임으로 가기
          </Link>
        ) : full ? (
          <Link className="button secondary large" href="/">
            내 모임으로
          </Link>
        ) : (
          <button
            type="button"
            className="button primary large"
            disabled={entering}
            aria-busy={entering}
            onClick={enter}
          >
            {entering ? '들어가는 중' : '참여하기'}
          </button>
        )}
      </div>
      <Photo name="river-picnic" alt="" sizes="(min-width: 960px) 45vw, 100vw" largeWidth={2400} eager />
    </main>
  )
}
